USE [CasinoSimPlatform_Core];
GO

/*
    FIX HTTP 500 SAU KHI VNPAY THANH TOÁN CÓ KHUYẾN MÃI

    Đồng bộ database với WalletLedgerEntryEntity hiện tại:
    - Bổ sung balance_before / balance_after nếu database cũ chưa có.
    - Backfill snapshot cho dữ liệu ledger cũ.
    - Sửa wallet.sp_wallet_apply_ledger để luôn ghi đủ snapshot.
    - Đồng bộ constraint trạng thái lệnh nạp với Web/Mobile.

    Script an toàn để chạy lại nhiều lần.
*/
SET XACT_ABORT ON;
GO

BEGIN TRY
    BEGIN TRAN;

    IF COL_LENGTH(N'wallet.wallet_ledger_entries', N'balance_before') IS NULL
    BEGIN
        ALTER TABLE [wallet].[wallet_ledger_entries]
        ADD [balance_before] bigint NULL;
    END;

    IF COL_LENGTH(N'wallet.wallet_ledger_entries', N'balance_after') IS NULL
    BEGIN
        ALTER TABLE [wallet].[wallet_ledger_entries]
        ADD [balance_after] bigint NULL;
    END;

    /*
       Khôi phục snapshot từ số dư hiện tại và hiệu ứng của các bút toán mới hơn.
       Các dòng đã có snapshot vẫn được giữ nguyên.
    */
    ;WITH LedgerEffect AS
    (
        SELECT
            le.id,
            le.wallet_id,
            CASE
                WHEN UPPER(le.direction) = N'CREDIT' THEN le.amount
                WHEN UPPER(le.direction) = N'DEBIT'  THEN -le.amount
                ELSE 0
            END AS current_effect,
            COALESCE(
                SUM(
                    CASE
                        WHEN UPPER(le.direction) = N'CREDIT' THEN le.amount
                        WHEN UPPER(le.direction) = N'DEBIT'  THEN -le.amount
                        ELSE 0
                    END
                ) OVER
                (
                    PARTITION BY le.wallet_id
                    ORDER BY le.created_at DESC, le.id DESC
                    ROWS BETWEEN UNBOUNDED PRECEDING AND 1 PRECEDING
                ),
                0
            ) AS later_effect
        FROM [wallet].[wallet_ledger_entries] le
    )
    UPDATE le
       SET le.balance_after  = w.available_balance - fx.later_effect,
           le.balance_before = (w.available_balance - fx.later_effect) - fx.current_effect
    FROM [wallet].[wallet_ledger_entries] le
    JOIN LedgerEffect fx ON fx.id = le.id
    JOIN [wallet].[wallets] w ON w.id = le.wallet_id
    WHERE le.balance_before IS NULL
       OR le.balance_after IS NULL;

    /* Trường hợp dữ liệu lỗi/khuyết ví cũ: không để ALTER NOT NULL bị chặn. */
    UPDATE [wallet].[wallet_ledger_entries]
       SET balance_before = COALESCE(balance_before, 0),
           balance_after  = COALESCE(balance_after, 0)
    WHERE balance_before IS NULL
       OR balance_after IS NULL;

    IF EXISTS
    (
        SELECT 1
        FROM sys.columns
        WHERE object_id = OBJECT_ID(N'wallet.wallet_ledger_entries')
          AND name = N'balance_before'
          AND is_nullable = 1
    )
    BEGIN
        ALTER TABLE [wallet].[wallet_ledger_entries]
        ALTER COLUMN [balance_before] bigint NOT NULL;
    END;

    IF EXISTS
    (
        SELECT 1
        FROM sys.columns
        WHERE object_id = OBJECT_ID(N'wallet.wallet_ledger_entries')
          AND name = N'balance_after'
          AND is_nullable = 1
    )
    BEGIN
        ALTER TABLE [wallet].[wallet_ledger_entries]
        ALTER COLUMN [balance_after] bigint NOT NULL;
    END;

    /* Đồng bộ status mà backend hiện đang sử dụng. */
    IF EXISTS
    (
        SELECT 1
        FROM sys.check_constraints
        WHERE name = N'CK_deposit_orders_status'
          AND parent_object_id = OBJECT_ID(N'payment.deposit_orders')
    )
    BEGIN
        ALTER TABLE [payment].[deposit_orders]
        DROP CONSTRAINT [CK_deposit_orders_status];
    END;

    ALTER TABLE [payment].[deposit_orders] WITH CHECK
    ADD CONSTRAINT [CK_deposit_orders_status]
    CHECK
    (
        [status] IN
        (
            N'PENDING', N'PROCESSING', N'SUCCESS', N'COMPLETED',
            N'FAILED', N'CANCELLED', N'EXPIRED'
        )
    );

    COMMIT;
END TRY
BEGIN CATCH
    IF @@TRANCOUNT > 0 ROLLBACK;
    THROW;
END CATCH;
GO

/*
   Stored procedure legacy/admin phải ghi snapshot giống JPA.
*/
CREATE OR ALTER PROCEDURE [wallet].[sp_wallet_apply_ledger]
    @WalletId bigint,
    @Type nvarchar(30),
    @Direction nvarchar(10),
    @Amount bigint,
    @RefType nvarchar(30),
    @RefId bigint,
    @IdempotencyKey nvarchar(120)
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;

    IF @Amount IS NULL OR @Amount <= 0
        THROW 50001, 'Amount must be > 0', 1;

    IF @Direction NOT IN (N'DEBIT', N'CREDIT')
        THROW 50002, 'Direction must be DEBIT or CREDIT', 1;

    BEGIN TRAN;

    IF EXISTS
    (
        SELECT 1
        FROM [wallet].[wallet_ledger_entries] WITH (UPDLOCK, HOLDLOCK)
        WHERE idempotency_key = @IdempotencyKey
    )
    BEGIN
        COMMIT;
        RETURN;
    END;

    DECLARE @BalanceBefore bigint;
    DECLARE @BalanceAfter bigint;

    SELECT @BalanceBefore = available_balance
    FROM [wallet].[wallets] WITH (UPDLOCK, HOLDLOCK)
    WHERE id = @WalletId;

    IF @BalanceBefore IS NULL
        THROW 50003, 'Wallet not found', 1;

    IF @Direction = N'DEBIT'
    BEGIN
        IF @BalanceBefore < @Amount
            THROW 50004, 'Insufficient balance', 1;

        SET @BalanceAfter = @BalanceBefore - @Amount;

        UPDATE [wallet].[wallets]
           SET available_balance = @BalanceAfter,
               updated_at = SYSUTCDATETIME()
        WHERE id = @WalletId;
    END
    ELSE
    BEGIN
        SET @BalanceAfter = @BalanceBefore + @Amount;

        UPDATE [wallet].[wallets]
           SET available_balance = @BalanceAfter,
               lifetime_earned = lifetime_earned
                   + CASE WHEN @Type IN (N'WIN', N'DEPOSIT', N'BONUS') THEN @Amount ELSE 0 END,
               updated_at = SYSUTCDATETIME()
        WHERE id = @WalletId;
    END;

    INSERT INTO [wallet].[wallet_ledger_entries]
    (
        wallet_id, type, direction, amount, ref_type, ref_id,
        idempotency_key, balance_before, balance_after
    )
    VALUES
    (
        @WalletId, @Type, @Direction, @Amount, @RefType, @RefId,
        @IdempotencyKey, @BalanceBefore, @BalanceAfter
    );

    COMMIT;
END;
GO

/* Kiểm tra nhanh sau khi chạy. */
SELECT
    COL_LENGTH(N'wallet.wallet_ledger_entries', N'balance_before') AS balance_before_exists,
    COL_LENGTH(N'wallet.wallet_ledger_entries', N'balance_after')  AS balance_after_exists;
GO

SELECT TOP (20)
    d.id,
    d.order_code,
    d.amount,
    d.status,
    d.selected_promotion_id,
    d.completed_at
FROM [payment].[deposit_orders] d
ORDER BY d.id DESC;
GO

SELECT TOP (20)
    le.id,
    le.wallet_id,
    le.type,
    le.direction,
    le.amount,
    le.balance_before,
    le.balance_after,
    le.ref_type,
    le.ref_id,
    le.idempotency_key,
    le.created_at
FROM [wallet].[wallet_ledger_entries] le
ORDER BY le.id DESC;
GO


SELECT TOP (20)
    pc.id,
    pc.promotion_id,
    pc.user_id,
    pc.granted_chip,
    pc.ref_type,
    pc.ref_id,
    pc.required_wager,
    pc.current_wager,
    pc.wagering_status,
    pc.claim_at
FROM [promo].[promotion_claims] pc
ORDER BY pc.id DESC;
GO

SELECT TOP (30)
    de.id,
    de.deposit_order_id,
    de.event_type,
    de.signature_ok,
    de.created_at,
    de.raw_payload
FROM [payment].[deposit_events] de
ORDER BY de.id DESC;
GO
