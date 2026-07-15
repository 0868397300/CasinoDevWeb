USE CasinoSimPlatform_Core;
GO

/* =========================================================
   GÓI NẠP NHANH - chuẩn tỷ giá 1 CHIP = 1.000 VND
   chip_amount = CHIP quy đổi gốc
   bonus_chip  = CHIP thưởng riêng của gói
   Tổng nhận   = chip_amount + bonus_chip
   ========================================================= */
MERGE payment.deposit_packages AS target
USING (VALUES
    (N'PKG_50K',   N'Gói 50K',  CAST(50000.00   AS decimal(18,2)), CAST(50   AS bigint), CAST(0   AS bigint), CAST(1 AS bit)),
    (N'PKG_100K',  N'Gói 100K', CAST(100000.00  AS decimal(18,2)), CAST(100  AS bigint), CAST(0   AS bigint), CAST(1 AS bit)),
    (N'PKG_200K',  N'Gói 200K', CAST(200000.00  AS decimal(18,2)), CAST(200  AS bigint), CAST(10  AS bigint), CAST(1 AS bit)),
    (N'PKG_500K',  N'Gói 500K', CAST(500000.00  AS decimal(18,2)), CAST(500  AS bigint), CAST(35  AS bigint), CAST(1 AS bit)),
    (N'PKG_1000K', N'Gói 1 triệu', CAST(1000000.00 AS decimal(18,2)), CAST(1000 AS bigint), CAST(100 AS bigint), CAST(1 AS bit)),
    (N'PKG_2000K', N'Gói 2 triệu', CAST(2000000.00 AS decimal(18,2)), CAST(2000 AS bigint), CAST(250 AS bigint), CAST(1 AS bit))
) AS source(code, name, price_amount, chip_amount, bonus_chip, is_active)
ON target.code = source.code
WHEN MATCHED THEN
    UPDATE SET
        target.name = source.name,
        target.price_amount = source.price_amount,
        target.chip_amount = source.chip_amount,
        target.bonus_chip = source.bonus_chip,
        target.is_active = source.is_active
WHEN NOT MATCHED THEN
    INSERT(code, name, price_amount, chip_amount, bonus_chip, is_active)
    VALUES(source.code, source.name, source.price_amount, source.chip_amount, source.bonus_chip, source.is_active);
GO

SELECT id, code, name, price_amount, chip_amount, bonus_chip,
       chip_amount + bonus_chip AS total_chip, is_active
FROM payment.deposit_packages
WHERE code IN (N'PKG_50K', N'PKG_100K', N'PKG_200K', N'PKG_500K', N'PKG_1000K', N'PKG_2000K')
ORDER BY price_amount;
GO
