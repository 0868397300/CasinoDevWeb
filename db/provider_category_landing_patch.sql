/*
  Patch UI provider/category landing
  - Bổ sung cột ảnh nếu DB cũ chưa có.
  - Cập nhật dữ liệu ảnh mặc định để trang provider lobby/category landing hiển thị đẹp.
  Chạy trên database CasinoSimPlatform_Core.
*/
USE [CasinoSimPlatform_Core];
GO

IF COL_LENGTH('game.game_providers', 'logo_url') IS NULL
    ALTER TABLE game.game_providers ADD logo_url NVARCHAR(500) NULL;
GO
IF COL_LENGTH('game.game_providers', 'banner_url') IS NULL
    ALTER TABLE game.game_providers ADD banner_url NVARCHAR(500) NULL;
GO
IF COL_LENGTH('game.game_categories', 'icon_url') IS NULL
    ALTER TABLE game.game_categories ADD icon_url NVARCHAR(500) NULL;
GO
IF COL_LENGTH('game.game_categories', 'banner_url') IS NULL
    ALTER TABLE game.game_categories ADD banner_url NVARCHAR(500) NULL;
GO

UPDATE game.game_categories
SET icon_url = COALESCE(NULLIF(icon_url, N''),
        CASE code
            WHEN N'CASINO' THEN N'/client/img/cat/casino.png'
            WHEN N'SLOTS' THEN N'/client/img/cat/slots.png'
            WHEN N'CARD' THEN N'/client/img/cat/card.png'
            ELSE N'/client/img/categories/default.png'
        END),
    banner_url = COALESCE(NULLIF(banner_url, N''),
        CASE code
            WHEN N'CASINO' THEN N'/client/img/banner/casino.jpg'
            WHEN N'SLOTS' THEN N'/client/img/banner/slots.jpg'
            WHEN N'CARD' THEN N'/client/img/banner/card.jpg'
            WHEN N'ELECTRONIC' THEN N'/client/img/banner/default.jpg'
            ELSE N'/client/img/banner/default.jpg'
        END);
GO

UPDATE game.game_providers
SET logo_url = COALESCE(NULLIF(logo_url, N''), N'/client/img/providers/internal.png'),
    banner_url = COALESCE(NULLIF(banner_url, N''), N'/client/img/providers/internal-banner.jpg');
GO

-- Sửa nhẹ dữ liệu mẫu cũ: ELECTRONIC đang dùng banner icon nhỏ, đổi sang banner ngang.
UPDATE game.game_categories
SET banner_url = N'/client/img/banner/default.jpg'
WHERE code = N'ELECTRONIC'
  AND (banner_url IS NULL OR banner_url = N'/client/img/cat/card.png');
GO
