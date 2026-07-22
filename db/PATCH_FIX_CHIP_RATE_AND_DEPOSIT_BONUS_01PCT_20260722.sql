USE CasinoSimPlatform_Core;
GO

/*
  Đồng bộ nghiệp vụ nạp tiền:
  - 1 CHIP = 1.000 VND.
  - Mọi đơn nạp thành công nhận thêm 0,1% CHIP gốc.
  - CHIP lưu BIGINT nên phần lẻ được làm tròn xuống.

  Ví dụ: 300.000.000 VND = 300.000 CHIP gốc + 300 CHIP thưởng 0,1%.
*/

-- Sửa ba gói seed hiện có về đúng tỷ giá, đồng thời giữ mức tổng ưu đãi hợp lý.
UPDATE payment.deposit_packages
SET chip_amount = 100,
    bonus_chip = 0
WHERE code = N'PKG_100K' AND price_amount = 100000;

UPDATE payment.deposit_packages
SET chip_amount = 200,
    bonus_chip = 20
WHERE code = N'PKG_200K' AND price_amount = 200000;

UPDATE payment.deposit_packages
SET chip_amount = 500,
    bonus_chip = 100
WHERE code = N'PKG_500K' AND price_amount = 500000;
GO

-- Đồng bộ stored procedure legacy/admin với logic Website + Mobile.
CREATE OR ALTER PROCEDURE [payment].[sp_deposit_mark_success_and_credit]
    @OrderCode nvarchar(60),
    @IdempotencyKey nvarchar(120)
AS
BEGIN
    SET NOCOUNT ON;
    BEGIN TRAN;

    DECLARE @orderId bigint, @userId bigint, @pkgId bigint, @status nvarchar(20), @walletId bigint;
    DECLARE @amount decimal(18,2)=0, @chip bigint=0, @bonus bigint=0, @paymentBonus bigint=0;

    SELECT @orderId=id, @userId=user_id, @pkgId=package_id, @status=status, @amount=amount
    FROM payment.deposit_orders WITH (UPDLOCK, HOLDLOCK)
    WHERE order_code=@OrderCode;

    IF @orderId IS NULL
        THROW 51001, 'Deposit order not found', 1;

    IF @status = N'SUCCESS'
    BEGIN
        COMMIT;
        RETURN;
    END

    IF EXISTS (
        SELECT 1
        FROM wallet.wallet_ledger_entries WITH (UPDLOCK, HOLDLOCK)
        WHERE idempotency_key=@IdempotencyKey
    )
    BEGIN
        UPDATE payment.deposit_orders
        SET status=N'SUCCESS', completed_at=SYSUTCDATETIME()
        WHERE id=@orderId;

        COMMIT;
        RETURN;
    END

    SET @chip = CONVERT(bigint, FLOOR(ISNULL(@amount, 0) / 1000.0));

    SELECT @bonus=bonus_chip
    FROM payment.deposit_packages
    WHERE id=@pkgId;

    IF @bonus IS NULL SET @bonus = 0;
    SET @paymentBonus = @chip / 1000;

    EXEC wallet.sp_wallet_create_for_user @UserId=@userId;

    SELECT @walletId=id
    FROM wallet.wallets WITH (UPDLOCK, HOLDLOCK)
    WHERE user_id=@userId AND currency_code=N'CHIP';

    IF @walletId IS NULL
        THROW 51002, 'Wallet not found/created', 1;

    DECLARE @totalChip bigint = @chip + @bonus + @paymentBonus;

    IF @totalChip <= 0
        THROW 51003, 'Deposit chip is invalid', 1;

    EXEC wallet.sp_wallet_apply_ledger
        @WalletId=@walletId,
        @Type=N'DEPOSIT',
        @Direction=N'CREDIT',
        @Amount=@totalChip,
        @RefType=N'DEPOSIT_ORDER',
        @RefId=@orderId,
        @IdempotencyKey=@IdempotencyKey;

    UPDATE payment.deposit_orders
    SET status=N'SUCCESS', completed_at=SYSUTCDATETIME()
    WHERE id=@orderId;

    COMMIT;
END
GO

SELECT id, code, name, price_amount, chip_amount, bonus_chip,
       CONVERT(bigint, FLOOR(price_amount / 1000.0)) AS expected_base_chip
FROM payment.deposit_packages
WHERE code IN (N'PKG_100K', N'PKG_200K', N'PKG_500K')
ORDER BY price_amount;
GO
