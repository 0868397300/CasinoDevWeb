USE CasinoSimPlatform;
GO

/* ============================================================
   PROMO PATCH 2026-03-09
   - Nạp đầu từ 100K thưởng 8.888 CHIP
   - Thêm nhiều promo nạp khác
   - Seed ảnh promo cho giao diện trung tâm khuyến mãi
   ============================================================ */

DECLARE @StartAt datetime2(3) = '2026-01-01T00:00:00.000';
DECLARE @EndAt   datetime2(3) = '2030-12-31T23:59:59.000';

/* =========================
   Helper: upsert promotion
   ========================= */

IF NOT EXISTS (SELECT 1 FROM promo.promotions WHERE code = N'ND100')
BEGIN
    INSERT INTO promo.promotions(code, name, thumbnail_url, banner_url, start_at, end_at, is_active, description)
    VALUES
    (
        N'ND100',
        N'Chào mừng tân thủ - Nạp đầu từ 100K',
        N'/client/img/promo/promo-nd100.svg',
        N'/client/img/promo/promo-nd100.svg',
        @StartAt, @EndAt, 1,
        N'Tài khoản có lần nạp thành công đầu tiên từ 100.000đ trở lên sẽ được cộng thêm 8.888 CHIP tự động.'
    );
END
ELSE
BEGIN
    UPDATE promo.promotions
       SET name = N'Chào mừng tân thủ - Nạp đầu từ 100K',
           thumbnail_url = N'/client/img/promo/promo-nd100.svg',
           banner_url = N'/client/img/promo/promo-nd100.svg',
           start_at = @StartAt,
           end_at = @EndAt,
           is_active = 1,
           description = N'Tài khoản có lần nạp thành công đầu tiên từ 100.000đ trở lên sẽ được cộng thêm 8.888 CHIP tự động.'
     WHERE code = N'ND100';
END

IF NOT EXISTS (SELECT 1 FROM promo.promotions WHERE code = N'DAILY1888')
BEGIN
    INSERT INTO promo.promotions(code, name, thumbnail_url, banner_url, start_at, end_at, is_active, description)
    VALUES
    (
        N'DAILY1888',
        N'Nạp đầu mỗi ngày từ 200K',
        N'/client/img/promo/promo-daily1888.svg',
        N'/client/img/promo/promo-daily1888.svg',
        @StartAt, @EndAt, 1,
        N'Đơn nạp thành công đầu tiên trong ngày từ 200.000đ trở lên được cộng thêm 1.888 CHIP.'
    );
END
ELSE
BEGIN
    UPDATE promo.promotions
       SET name = N'Nạp đầu mỗi ngày từ 200K',
           thumbnail_url = N'/client/img/promo/promo-daily1888.svg',
           banner_url = N'/client/img/promo/promo-daily1888.svg',
           start_at = @StartAt,
           end_at = @EndAt,
           is_active = 1,
           description = N'Đơn nạp thành công đầu tiên trong ngày từ 200.000đ trở lên được cộng thêm 1.888 CHIP.'
     WHERE code = N'DAILY1888';
END

IF NOT EXISTS (SELECT 1 FROM promo.promotions WHERE code = N'WEEKEND6888')
BEGIN
    INSERT INTO promo.promotions(code, name, thumbnail_url, banner_url, start_at, end_at, is_active, description)
    VALUES
    (
        N'WEEKEND6888',
        N'Cuối tuần bùng nổ - Nạp 300K',
        N'/client/img/promo/promo-weekend6888.svg',
        N'/client/img/promo/promo-weekend6888.svg',
        @StartAt, @EndAt, 1,
        N'Vào thứ Bảy hoặc Chủ nhật, đơn nạp từ 300.000đ trở lên sẽ được cộng thêm 6.888 CHIP.'
    );
END
ELSE
BEGIN
    UPDATE promo.promotions
       SET name = N'Cuối tuần bùng nổ - Nạp 300K',
           thumbnail_url = N'/client/img/promo/promo-weekend6888.svg',
           banner_url = N'/client/img/promo/promo-weekend6888.svg',
           start_at = @StartAt,
           end_at = @EndAt,
           is_active = 1,
           description = N'Vào thứ Bảy hoặc Chủ nhật, đơn nạp từ 300.000đ trở lên sẽ được cộng thêm 6.888 CHIP.'
     WHERE code = N'WEEKEND6888';
END

IF NOT EXISTS (SELECT 1 FROM promo.promotions WHERE code = N'VIP18888')
BEGIN
    INSERT INTO promo.promotions(code, name, thumbnail_url, banner_url, start_at, end_at, is_active, description)
    VALUES
    (
        N'VIP18888',
        N'Nạp lớn thưởng lớn từ 1.000K',
        N'/client/img/promo/promo-vip18888.svg',
        N'/client/img/promo/promo-vip18888.svg',
        @StartAt, @EndAt, 1,
        N'Đơn nạp từ 1.000.000đ trở lên sẽ được cộng thêm 18.888 CHIP. Phù hợp phân khúc người chơi giá trị cao.'
    );
END
ELSE
BEGIN
    UPDATE promo.promotions
       SET name = N'Nạp lớn thưởng lớn từ 1.000K',
           thumbnail_url = N'/client/img/promo/promo-vip18888.svg',
           banner_url = N'/client/img/promo/promo-vip18888.svg',
           start_at = @StartAt,
           end_at = @EndAt,
           is_active = 1,
           description = N'Đơn nạp từ 1.000.000đ trở lên sẽ được cộng thêm 18.888 CHIP. Phù hợp phân khúc người chơi giá trị cao.'
     WHERE code = N'VIP18888';
END

IF NOT EXISTS (SELECT 1 FROM promo.promotions WHERE code = N'MEGA3888')
BEGIN
    INSERT INTO promo.promotions(code, name, thumbnail_url, banner_url, start_at, end_at, is_active, description)
    VALUES
    (
        N'MEGA3888',
        N'Nạp 500K nhận thêm 3.888 CHIP',
        N'/client/img/promo/promo-daily1888.svg',
        N'/client/img/promo/promo-daily1888.svg',
        @StartAt, @EndAt, 1,
        N'Đơn nạp từ 500.000đ trở lên nhận thêm 3.888 CHIP. Có thể dùng làm tầng thưởng giữa để kích thích nâng mốc nạp.'
    );
END
ELSE
BEGIN
    UPDATE promo.promotions
       SET name = N'Nạp 500K nhận thêm 3.888 CHIP',
           thumbnail_url = N'/client/img/promo/promo-daily1888.svg',
           banner_url = N'/client/img/promo/promo-daily1888.svg',
           start_at = @StartAt,
           end_at = @EndAt,
           is_active = 1,
           description = N'Đơn nạp từ 500.000đ trở lên nhận thêm 3.888 CHIP. Có thể dùng làm tầng thưởng giữa để kích thích nâng mốc nạp.'
     WHERE code = N'MEGA3888';
END
GO

/* =========================
   Reset + seed rules
   ========================= */
DECLARE @PromoId bigint;

SELECT @PromoId = id FROM promo.promotions WHERE code = N'ND100';
DELETE FROM promo.promotion_rules WHERE promotion_id = @PromoId;
INSERT INTO promo.promotion_rules(promotion_id, rule_type, params_json, max_claims_per_user)
VALUES(@PromoId, N'FIRST_DEPOSIT', N'{"minAmount":100000,"bonusChip":8888}', 1);

SELECT @PromoId = id FROM promo.promotions WHERE code = N'DAILY1888';
DELETE FROM promo.promotion_rules WHERE promotion_id = @PromoId;
INSERT INTO promo.promotion_rules(promotion_id, rule_type, params_json, max_claims_per_user)
VALUES(@PromoId, N'DAILY_FIRST_DEPOSIT', N'{"minAmount":200000,"bonusChip":1888}', 99999);

SELECT @PromoId = id FROM promo.promotions WHERE code = N'WEEKEND6888';
DELETE FROM promo.promotion_rules WHERE promotion_id = @PromoId;
INSERT INTO promo.promotion_rules(promotion_id, rule_type, params_json, max_claims_per_user)
VALUES(@PromoId, N'WEEKEND_DEPOSIT', N'{"minAmount":300000,"bonusChip":6888}', 99999);

SELECT @PromoId = id FROM promo.promotions WHERE code = N'VIP18888';
DELETE FROM promo.promotion_rules WHERE promotion_id = @PromoId;
INSERT INTO promo.promotion_rules(promotion_id, rule_type, params_json, max_claims_per_user)
VALUES(@PromoId, N'DEPOSIT_AMOUNT', N'{"minAmount":1000000,"bonusChip":18888}', 99999);

SELECT @PromoId = id FROM promo.promotions WHERE code = N'MEGA3888';
DELETE FROM promo.promotion_rules WHERE promotion_id = @PromoId;
INSERT INTO promo.promotion_rules(promotion_id, rule_type, params_json, max_claims_per_user)
VALUES(@PromoId, N'DEPOSIT_AMOUNT', N'{"minAmount":500000,"bonusChip":3888}', 99999);
GO

/* =========================
   Optional: thêm gói nạp to hơn để show giao diện đẹp hơn
   ========================= */
IF NOT EXISTS (SELECT 1 FROM payment.deposit_packages WHERE code = N'PKG_1000K')
BEGIN
    INSERT INTO payment.deposit_packages(code, name, price_amount, chip_amount, bonus_chip, is_active)
    VALUES (N'PKG_1000K', N'Gói 1M', 1000000.00, 110000, 10000, 1);
END

IF NOT EXISTS (SELECT 1 FROM payment.deposit_packages WHERE code = N'PKG_2000K')
BEGIN
    INSERT INTO payment.deposit_packages(code, name, price_amount, chip_amount, bonus_chip, is_active)
    VALUES (N'PKG_2000K', N'Gói 2M', 2000000.00, 225000, 25000, 1);
END
GO

SELECT code, name, is_active, start_at, end_at
FROM promo.promotions
WHERE code IN (N'ND100', N'DAILY1888', N'WEEKEND6888', N'VIP18888', N'MEGA3888')
ORDER BY id DESC;
GO
