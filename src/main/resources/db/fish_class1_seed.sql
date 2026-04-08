/*
   FISH_01 - class 1 seed patch
   Dùng khi DB hiện tại chưa có game bắn cá và 6 phòng cơ bản.
*/
USE [CasinoSimPlatform_Core]
GO

DECLARE @ElectronicCategoryId BIGINT = (SELECT TOP 1 id FROM game.game_categories WHERE code = N'ELECTRONIC');
DECLARE @InternalProviderId   BIGINT = (SELECT TOP 1 id FROM game.game_providers  WHERE code = N'INTERNAL');
DECLARE @FishGameTypeId       BIGINT = (SELECT TOP 1 id FROM game.game_types      WHERE code = N'FISH_ARCADE');

IF @FishGameTypeId IS NULL
BEGIN
    INSERT INTO game.game_types(code, name, description, is_active)
    VALUES (N'FISH_ARCADE', N'Bắn cá', N'Fish shooting arcade', 1);
    SET @FishGameTypeId = SCOPE_IDENTITY();
END
GO

DECLARE @ElectronicCategoryId BIGINT = (SELECT TOP 1 id FROM game.game_categories WHERE code = N'ELECTRONIC');
DECLARE @InternalProviderId   BIGINT = (SELECT TOP 1 id FROM game.game_providers  WHERE code = N'INTERNAL');
DECLARE @FishGameTypeId       BIGINT = (SELECT TOP 1 id FROM game.game_types      WHERE code = N'FISH_ARCADE');

IF @ElectronicCategoryId IS NULL OR @InternalProviderId IS NULL OR @FishGameTypeId IS NULL
    THROW 50020, N'Thieu category ELECTRONIC, provider INTERNAL hoac game type FISH_ARCADE', 1;

IF NOT EXISTS (SELECT 1 FROM game.games WHERE code = N'FISH_01')
BEGIN
    IF COL_LENGTH('game.games','thumbnail_url') IS NOT NULL AND COL_LENGTH('game.games','banner_url') IS NOT NULL AND COL_LENGTH('game.games','game_type_id') IS NOT NULL
    BEGIN
        INSERT INTO game.games(code, name, thumbnail_url, banner_url, category_id, provider_id, game_type_id, status, min_bet, max_bet, has_demo, created_at, updated_at)
        VALUES (N'FISH_01', N'Bắn Cá - Long Cung Săn Thưởng',
                N'/client/img/games/fish-kingdom.jpg', N'/client/img/banner/fish-kingdom.jpg',
                @ElectronicCategoryId, @InternalProviderId, @FishGameTypeId, N'ACTIVE', 10, 200000, 1, SYSUTCDATETIME(), SYSUTCDATETIME());
    END
    ELSE
    BEGIN
        INSERT INTO game.games(code, name, category_id, provider_id, status, min_bet, max_bet, has_demo)
        VALUES (N'FISH_01', N'Bắn Cá - Long Cung Săn Thưởng', @ElectronicCategoryId, @InternalProviderId, N'ACTIVE', 10, 200000, 1);
    END
END
GO

DECLARE @FishGameId BIGINT = (SELECT TOP 1 id FROM game.games WHERE code = N'FISH_01');

IF NOT EXISTS (SELECT 1 FROM game.jackpot_pools WHERE game_id = @FishGameId)
BEGIN
    INSERT INTO game.jackpot_pools(game_id, pool_balance, contribution_rate)
    VALUES (@FishGameId, 1888888, CAST(0.0125 AS DECIMAL(18,6)));
END
GO

DECLARE @FishGameId BIGINT = (SELECT TOP 1 id FROM game.games WHERE code = N'FISH_01');

;WITH room_seed AS (
    SELECT *
    FROM (VALUES
        (N'FISH_R01', N'Bắn Cá San Hô',       N'ACTIVE', N'CHIP', 10,   500,   50),
        (N'FISH_R02', N'Bắn Cá Kho Báu',      N'ACTIVE', N'CHIP', 20,  1000,   50),
        (N'FISH_R03', N'Bắn Cá Phú Quý',      N'ACTIVE', N'CHIP', 50,  3000,   50),
        (N'FISH_R04', N'Bắn Cá Long Cung',    N'ACTIVE', N'CHIP',100,  6000,   50),
        (N'FISH_R05', N'Bắn Cá Điện Quang',   N'ACTIVE', N'CHIP',200, 12000,   50),
        (N'FISH_R06', N'Bắn Cá Hoàng Gia',    N'ACTIVE', N'CHIP',500, 30000,   50)
    ) v(room_code, name, status, mode, min_bet, max_bet, max_players)
)
INSERT INTO game.game_rooms(game_id, room_code, name, status, mode, min_bet, max_bet, max_players, created_at)
SELECT @FishGameId, s.room_code, s.name, s.status, s.mode, s.min_bet, s.max_bet, s.max_players, SYSUTCDATETIME()
FROM room_seed s
WHERE NOT EXISTS (
    SELECT 1 FROM game.game_rooms r WHERE r.game_id = @FishGameId AND r.room_code = s.room_code
);
GO
