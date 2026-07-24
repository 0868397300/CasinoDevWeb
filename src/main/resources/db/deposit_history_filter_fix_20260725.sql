USE [CasinoSimPlatform_Core];
GO
SET XACT_ABORT ON;
GO

BEGIN TRY
    BEGIN TRANSACTION;

    /*
      Đồng bộ 6 mốc nạp nhanh Website + Mobile.
      Quy tắc duy nhất: 1 CHIP = 1.000 VND.
      Thưởng thanh toán 0,4% được backend tính khi đơn SUCCESS.
    */
    MERGE payment.deposit_packages AS target
    USING (VALUES
        (N'PKG_100K', N'100 CHIP',    CAST(100000   AS decimal(18,2)), CAST(100   AS bigint), CAST(0 AS bigint), CAST(1 AS bit)),
        (N'PKG_200K', N'200 CHIP',    CAST(200000   AS decimal(18,2)), CAST(200   AS bigint), CAST(0 AS bigint), CAST(1 AS bit)),
        (N'PKG_500K', N'500 CHIP',    CAST(500000   AS decimal(18,2)), CAST(500   AS bigint), CAST(0 AS bigint), CAST(1 AS bit)),
        (N'PKG_1M',   N'1.000 CHIP',  CAST(1000000  AS decimal(18,2)), CAST(1000  AS bigint), CAST(0 AS bigint), CAST(1 AS bit)),
        (N'PKG_5M',   N'5.000 CHIP',  CAST(5000000  AS decimal(18,2)), CAST(5000  AS bigint), CAST(0 AS bigint), CAST(1 AS bit)),
        (N'PKG_10M',  N'10.000 CHIP', CAST(10000000 AS decimal(18,2)), CAST(10000 AS bigint), CAST(0 AS bigint), CAST(1 AS bit))
    ) AS src(code, name, price_amount, chip_amount, bonus_chip, is_active)
    ON target.code = src.code
    WHEN MATCHED THEN UPDATE SET
        target.name = src.name,
        target.price_amount = src.price_amount,
        target.chip_amount = src.chip_amount,
        target.bonus_chip = src.bonus_chip,
        target.is_active = src.is_active
    WHEN NOT MATCHED THEN INSERT
        (code, name, price_amount, chip_amount, bonus_chip, is_active, created_at)
    VALUES
        (src.code, src.name, src.price_amount, src.chip_amount,
         src.bonus_chip, src.is_active, SYSUTCDATETIME());

    /* Tắt các gói cũ để màn admin/API không còn lẫn 10.000/21.000/55.000 CHIP. */
    UPDATE payment.deposit_packages
       SET is_active = 0
     WHERE code NOT IN (N'PKG_100K', N'PKG_200K', N'PKG_500K', N'PKG_1M', N'PKG_5M', N'PKG_10M')
       AND is_active = 1;

    /* Index phục vụ lọc ngày/trạng thái và phân trang lịch sử nạp. */
    IF NOT EXISTS (
        SELECT 1 FROM sys.indexes
        WHERE object_id = OBJECT_ID(N'payment.deposit_orders')
          AND name = N'IX_deposit_orders_user_status_created'
    )
    BEGIN
        CREATE NONCLUSTERED INDEX IX_deposit_orders_user_status_created
            ON payment.deposit_orders(user_id ASC, status ASC, created_at DESC)
            INCLUDE (amount, completed_at, order_code, package_id,
                     selected_promotion_id, bank_code, gateway);
    END;

    /* Index phục vụ lịch sử rút có lọc và phân trang. */
    IF OBJECT_ID(N'payment.withdraw_requests', N'U') IS NOT NULL
       AND NOT EXISTS (
            SELECT 1 FROM sys.indexes
            WHERE object_id = OBJECT_ID(N'payment.withdraw_requests')
              AND name = N'IX_withdraw_requests_user_status_created'
       )
    BEGIN
        CREATE NONCLUSTERED INDEX IX_withdraw_requests_user_status_created
            ON payment.withdraw_requests(user_id ASC, status ASC, created_at DESC)
            INCLUDE (amount_chip, decided_at, bank_code, bank_account_no);
    END;

    /* Index phục vụ lịch sử biến động ví có lọc và phân trang. */
    IF OBJECT_ID(N'wallet.wallet_ledger_entries', N'U') IS NOT NULL
       AND COL_LENGTH(N'wallet.wallet_ledger_entries', N'balance_before') IS NOT NULL
       AND COL_LENGTH(N'wallet.wallet_ledger_entries', N'balance_after') IS NOT NULL
       AND NOT EXISTS (
            SELECT 1 FROM sys.indexes
            WHERE object_id = OBJECT_ID(N'wallet.wallet_ledger_entries')
              AND name = N'IX_wallet_ledger_wallet_created'
       )
    BEGIN
        CREATE NONCLUSTERED INDEX IX_wallet_ledger_wallet_created
            ON wallet.wallet_ledger_entries(wallet_id ASC, created_at DESC)
            INCLUDE (type, direction, amount, ref_type, ref_id,
                     balance_before, balance_after);
    END;

    COMMIT TRANSACTION;
END TRY
BEGIN CATCH
    IF @@TRANCOUNT > 0 ROLLBACK TRANSACTION;
    THROW;
END CATCH;
GO

SELECT id, code, name, price_amount, chip_amount, bonus_chip, is_active
FROM payment.deposit_packages
ORDER BY is_active DESC, price_amount ASC;
GO
