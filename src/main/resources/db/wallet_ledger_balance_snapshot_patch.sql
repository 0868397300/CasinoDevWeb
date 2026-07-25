USE [CasinoSimPlatform_Core]
GO

/* ============================================================
   WALLET LEDGER: lưu cố định số dư trước/sau mỗi giao dịch
   - Chạy được cho cả DB mới import và DB cũ đang có dữ liệu.
   - Dữ liệu cũ được backfill theo cùng quy tắc lịch sử trước đây.
   ============================================================ */

IF COL_LENGTH(N'wallet.wallet_ledger_entries', N'balance_before') IS NULL
BEGIN
    ALTER TABLE wallet.wallet_ledger_entries
        ADD balance_before bigint NULL;
END
GO

IF COL_LENGTH(N'wallet.wallet_ledger_entries', N'balance_after') IS NULL
BEGIN
    ALTER TABLE wallet.wallet_ledger_entries
        ADD balance_after bigint NULL;
END
GO

/* Backfill dữ liệu cũ từ số dư khả dụng hiện tại và chuỗi ledger.
   Sắp xếp created_at + id giúp kết quả ổn định khi nhiều giao dịch cùng thời điểm. */
;WITH ledger_delta AS (
    SELECT
        e.id,
        e.wallet_id,
        CASE
            WHEN UPPER(e.direction) = N'CREDIT' THEN e.amount
            WHEN UPPER(e.direction) = N'DEBIT' THEN -e.amount
            ELSE 0
        END AS delta,
        w.available_balance
    FROM wallet.wallet_ledger_entries e
    INNER JOIN wallet.wallets w ON w.id = e.wallet_id
), ledger_snapshot AS (
    SELECT
        id,
        delta,
        available_balance - COALESCE(
            SUM(delta) OVER (
                PARTITION BY wallet_id
                ORDER BY created_at DESC, id DESC
                ROWS BETWEEN UNBOUNDED PRECEDING AND 1 PRECEDING
            ),
            0
        ) AS balance_after_calc
    FROM (
        SELECT d.*, e.created_at
        FROM ledger_delta d
        INNER JOIN wallet.wallet_ledger_entries e ON e.id = d.id
    ) src
)
UPDATE e
SET
    e.balance_after = s.balance_after_calc,
    e.balance_before = s.balance_after_calc - s.delta
FROM wallet.wallet_ledger_entries e
INNER JOIN ledger_snapshot s ON s.id = e.id
WHERE e.balance_before IS NULL OR e.balance_after IS NULL;
GO

IF EXISTS (
    SELECT 1
    FROM wallet.wallet_ledger_entries
    WHERE balance_before IS NULL OR balance_after IS NULL
)
BEGIN
    THROW 50120, N'Không thể backfill balance_before/balance_after cho toàn bộ ledger.', 1;
END
GO

ALTER TABLE wallet.wallet_ledger_entries
    ALTER COLUMN balance_before bigint NOT NULL;
GO
ALTER TABLE wallet.wallet_ledger_entries
    ALTER COLUMN balance_after bigint NOT NULL;
GO

/* Stored procedure game/wallet phải ghi snapshot ngay trong cùng transaction. */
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

    BEGIN TRY
        BEGIN TRAN;

        IF EXISTS (
            SELECT 1
            FROM wallet.wallet_ledger_entries WITH (UPDLOCK, HOLDLOCK)
            WHERE idempotency_key = @IdempotencyKey
        )
        BEGIN
            COMMIT;
            RETURN;
        END

        DECLARE @BalanceBefore bigint;
        DECLARE @BalanceAfter bigint;

        SELECT @BalanceBefore = available_balance
        FROM wallet.wallets WITH (UPDLOCK, HOLDLOCK)
        WHERE id = @WalletId;

        IF @BalanceBefore IS NULL
            THROW 50003, 'Wallet not found', 1;

        IF @Direction = N'DEBIT'
        BEGIN
            IF @BalanceBefore < @Amount
                THROW 50004, 'Insufficient balance', 1;

            SET @BalanceAfter = @BalanceBefore - @Amount;

            UPDATE wallet.wallets
            SET available_balance = @BalanceAfter,
                updated_at = SYSUTCDATETIME()
            WHERE id = @WalletId;
        END
        ELSE
        BEGIN
            SET @BalanceAfter = @BalanceBefore + @Amount;

            UPDATE wallet.wallets
            SET available_balance = @BalanceAfter,
                lifetime_earned = lifetime_earned
                    + CASE WHEN @Type IN (N'WIN', N'DEPOSIT', N'BONUS') THEN @Amount ELSE 0 END,
                updated_at = SYSUTCDATETIME()
            WHERE id = @WalletId;
        END

        INSERT INTO wallet.wallet_ledger_entries(
            wallet_id,
            type,
            direction,
            amount,
            ref_type,
            ref_id,
            idempotency_key,
            balance_before,
            balance_after
        )
        VALUES (
            @WalletId,
            @Type,
            @Direction,
            @Amount,
            @RefType,
            @RefId,
            @IdempotencyKey,
            @BalanceBefore,
            @BalanceAfter
        );

        COMMIT;
    END TRY
    BEGIN CATCH
        IF @@TRANCOUNT > 0
            ROLLBACK;
        THROW;
    END CATCH
END
GO

PRINT N'Đã bổ sung balance_before/balance_after và cập nhật sp_wallet_apply_ledger.';
GO
