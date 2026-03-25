USE [CasinoSimPlatform_Core];
GO
SET NOCOUNT ON;
GO

DECLARE @cfg nvarchar(max) = N'{
  "engine": "TAIXIU_V1",
  "bettingSeconds": 10,
  "revealSeconds": 5,
  "chipCurrency": "CHIP",
  "chipRate": {"vnd": 1000, "chip": 1},
  "odds": {"TAI": 1.985, "XIU": 1.985},
  "triplesAreHouseWin": true,
  "betTypes": ["TAI", "XIU"]
}';

DECLARE @catCasino bigint = (SELECT TOP 1 id FROM game.game_categories WHERE code = N'CASINO');
DECLARE @provInternal bigint = (SELECT TOP 1 id FROM game.game_providers WHERE code = N'INTERNAL');
DECLARE @typeTaixiu bigint = (SELECT TOP 1 id FROM game.game_types WHERE code = N'TAIXIU');

IF @catCasino IS NULL
BEGIN
    INSERT INTO game.game_categories(code, name, icon_url, banner_url, display_order, is_active)
    VALUES (N'CASINO', N'Casino', N'/client/img/categories/casino.png', N'/client/img/banner/casino.jpg', 10, 1);
    SET @catCasino = SCOPE_IDENTITY();
END
ELSE IF COL_LENGTH('game.game_categories', 'is_active') IS NOT NULL
BEGIN
    UPDATE game.game_categories
       SET name = ISNULL(name, N'Casino'),
           display_order = CASE WHEN ISNULL(display_order, 0) = 0 THEN 10 ELSE display_order END,
           is_active = 1
     WHERE id = @catCasino;
END

IF @provInternal IS NULL
BEGIN
    INSERT INTO game.game_providers(code, name, website, logo_url, banner_url, is_active)
    VALUES (N'INTERNAL', N'Internal Studio', NULL, NULL, NULL, 1);
    SET @provInternal = SCOPE_IDENTITY();
END
ELSE IF COL_LENGTH('game.game_providers', 'is_active') IS NOT NULL
BEGIN
    UPDATE game.game_providers
       SET name = ISNULL(name, N'Internal Studio'),
           is_active = 1
     WHERE id = @provInternal;
END

IF @typeTaixiu IS NULL
BEGIN
    INSERT INTO game.game_types(code, name, description, is_active)
    VALUES (N'TAIXIU', N'Tài Xỉu (Sic Bo)', N'Round-based dice engine', 1);
    SET @typeTaixiu = SCOPE_IDENTITY();
END
ELSE IF COL_LENGTH('game.game_types', 'is_active') IS NOT NULL
BEGIN
    UPDATE game.game_types
       SET name = ISNULL(name, N'Tài Xỉu (Sic Bo)'),
           is_active = 1
     WHERE id = @typeTaixiu;
END

IF NOT EXISTS (SELECT 1 FROM game.games WHERE code = N'TAIXIU_01')
BEGIN
    INSERT INTO game.games(code, name, thumbnail_url, banner_url, category_id, provider_id, game_type_id, status, min_bet, max_bet, has_demo)
    VALUES (N'TAIXIU_01', N'Tài Xỉu', N'/client/img/games/taixiu.jpg', N'/client/img/banner/taixiu.jpg', @catCasino, @provInternal, @typeTaixiu, N'ACTIVE', 7, 500000, 1);
END
ELSE
BEGIN
    UPDATE game.games
       SET category_id = @catCasino,
           provider_id = @provInternal,
           game_type_id = @typeTaixiu,
           status = N'ACTIVE',
           min_bet = 7,
           max_bet = 500000,
           has_demo = 1,
           thumbnail_url = COALESCE(thumbnail_url, N'/client/img/games/taixiu.jpg'),
           banner_url = COALESCE(banner_url, N'/client/img/banner/taixiu.jpg'),
           updated_at = SYSUTCDATETIME()
     WHERE code = N'TAIXIU_01';
END

DECLARE @gameId bigint = (SELECT TOP 1 id FROM game.games WHERE code = N'TAIXIU_01');
IF @gameId IS NULL
BEGIN
    RAISERROR(N'Không tìm thấy game TAIXIU_01 sau khi seed.', 16, 1);
    RETURN;
END

;WITH room_seed AS (
    SELECT * FROM (VALUES
        (N'TX01', N'Phòng Người Mới',  N'ACTIVE', N'CHIP', CAST(7 AS bigint),    CAST(400 AS bigint),    120),
        (N'TX02', N'Phòng Phổ Thông',  N'ACTIVE', N'CHIP', CAST(70 AS bigint),   CAST(4000 AS bigint),   120),
        (N'TX03', N'Phòng Cao Thủ',    N'ACTIVE', N'CHIP', CAST(700 AS bigint),  CAST(40000 AS bigint),  120),
        (N'TX04', N'Phòng Đại Sư',     N'ACTIVE', N'CHIP', CAST(1700 AS bigint), CAST(80000 AS bigint),  120),
        (N'TX05', N'Phòng Kim Cương',  N'ACTIVE', N'CHIP', CAST(3000 AS bigint), CAST(120000 AS bigint), 120),
        (N'TX06', N'Phòng Chí Tôn',    N'ACTIVE', N'CHIP', CAST(5000 AS bigint), CAST(200000 AS bigint), 120)
    ) v(room_code, room_name, status, mode, min_bet, max_bet, max_players)
)
MERGE game.game_rooms AS target
USING room_seed AS src
   ON target.game_id = @gameId AND target.room_code = src.room_code
WHEN MATCHED THEN
    UPDATE SET
        name = src.room_name,
        status = src.status,
        mode = src.mode,
        min_bet = src.min_bet,
        max_bet = src.max_bet,
        max_players = src.max_players
WHEN NOT MATCHED BY TARGET THEN
    INSERT (game_id, room_code, name, status, mode, min_bet, max_bet, max_players)
    VALUES (@gameId, src.room_code, src.room_name, src.status, src.mode, src.min_bet, src.max_bet, src.max_players);

DECLARE @existingRuleId bigint = NULL;
DECLARE @nextVersion int = 1;

IF OBJECT_ID('game.game_rule_sets', 'U') IS NOT NULL
   AND COL_LENGTH('game.game_rule_sets', 'version') IS NOT NULL
   AND COL_LENGTH('game.game_rule_sets', 'config_json') IS NOT NULL
BEGIN
    SELECT TOP 1 @existingRuleId = id
    FROM game.game_rule_sets
    WHERE game_id = @gameId AND config_json = @cfg
    ORDER BY version DESC, id DESC;

    IF @existingRuleId IS NULL
    BEGIN
        SELECT @nextVersion = ISNULL(MAX(version), 0) + 1
        FROM game.game_rule_sets
        WHERE game_id = @gameId;

        UPDATE game.game_rule_sets
           SET is_active = 0
         WHERE game_id = @gameId AND is_active = 1;

        INSERT INTO game.game_rule_sets(game_id, version, config_json, is_active)
        VALUES (@gameId, @nextVersion, @cfg, 1);

        SET @existingRuleId = SCOPE_IDENTITY();
    END
    ELSE
    BEGIN
        UPDATE game.game_rule_sets
           SET is_active = CASE WHEN id = @existingRuleId THEN 1 ELSE 0 END
         WHERE game_id = @gameId;
    END
END

IF @existingRuleId IS NOT NULL
   AND OBJECT_ID('game.game_rule_bindings', 'U') IS NOT NULL
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM game.game_rule_bindings
        WHERE game_id = @gameId AND room_id IS NULL AND ruleset_id = @existingRuleId
    )
    BEGIN
        DELETE FROM game.game_rule_bindings
        WHERE game_id = @gameId AND room_id IS NULL;

        INSERT INTO game.game_rule_bindings(game_id, room_id, ruleset_id, odds_profile_id)
        VALUES (@gameId, NULL, @existingRuleId, NULL);
    END
END

SELECT g.id, g.code, g.name, g.min_bet, g.max_bet, g.thumbnail_url, g.banner_url
FROM game.games g
WHERE g.id = @gameId;

SELECT room_code, name, min_bet, max_bet, max_players, status
FROM game.game_rooms
WHERE game_id = @gameId
ORDER BY room_code;
GO
