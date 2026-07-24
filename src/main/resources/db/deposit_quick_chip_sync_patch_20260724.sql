USE [CasinoSimPlatform_Core];
GO
SET XACT_ABORT ON;
GO

BEGIN TRY
    BEGIN TRANSACTION;

    /*
      Đồng bộ gói nạp nhanh Website + Mobile.
      Quy tắc: 1 CHIP = 1.000 VND.
      Thưởng thanh toán 0,4% được backend tính khi đơn SUCCESS.
      bonus_chip của gói = 0 để không cộng thưởng hai lần.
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

    /* Tối ưu lọc trạng thái, ngày và phân trang lịch sử nạp. */
    IF NOT EXISTS (
        SELECT 1
        FROM sys.indexes
        WHERE object_id = OBJECT_ID(N'payment.deposit_orders')
          AND name = N'IX_deposit_orders_user_status_created'
    )
    BEGIN
        CREATE NONCLUSTERED INDEX IX_deposit_orders_user_status_created
            ON payment.deposit_orders(user_id ASC, status ASC, created_at DESC)
            INCLUDE (amount, completed_at, order_code, package_id,
                     selected_promotion_id, bank_code, gateway);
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
WHERE code IN (N'PKG_100K',N'PKG_200K',N'PKG_500K',N'PKG_1M',N'PKG_5M',N'PKG_10M')
ORDER BY price_amount;
GO
