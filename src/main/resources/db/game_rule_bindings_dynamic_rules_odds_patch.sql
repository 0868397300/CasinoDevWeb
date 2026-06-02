USE CasinoSimPlatform_Core;
GO

/* ============================================================
   Dynamic rules / odds for room client
   - game.game_rule_bindings binds a game or a specific room to:
     + game.game_rule_sets.config_json
     + game.odds_profiles.params_json
   - room_id = NULL means default for every room of the game.
   - room-specific binding overrides default binding.
   ============================================================ */

DECLARE @now datetime2 = SYSUTCDATETIME();

/* =========================
   TÀI XỈU default rules/odds
   ========================= */
DECLARE @txGameId bigint = (SELECT TOP 1 id FROM game.games WHERE code = N'TAIXIU_01');
IF @txGameId IS NOT NULL
BEGIN
    DECLARE @txRuleId bigint = (
        SELECT TOP 1 id FROM game.game_rule_sets
        WHERE game_id = @txGameId AND version = 1
        ORDER BY id DESC
    );
    IF @txRuleId IS NULL
    BEGIN
        INSERT INTO game.game_rule_sets(game_id, version, config_json, is_active, created_at)
        VALUES (@txGameId, 1, N'{
          "name":"Luật Tài Xỉu chuẩn",
          "engine":"TAIXIU_DICE_3D6",
          "dice":3,
          "tai":{"min":11,"max":17},
          "xiu":{"min":4,"max":10},
          "bao":{"triple":true,"mainBetLoseOnTriple":true},
          "bettingSeconds":10,
          "revealSeconds":5
        }', 1, @now);
        SET @txRuleId = SCOPE_IDENTITY();
    END

    DECLARE @txOddsId bigint = (SELECT TOP 1 id FROM game.odds_profiles WHERE code = N'TAIXIU_STD_1985');
    IF @txOddsId IS NULL
    BEGIN
        INSERT INTO game.odds_profiles(code, name, params_json, is_active, created_at)
        VALUES (N'TAIXIU_STD_1985', N'Tài Xỉu chuẩn x1.985', N'{
          "TAI":1.985,
          "XIU":1.985,
          "odds":{"TAI":1.985,"XIU":1.985}
        }', 1, @now);
        SET @txOddsId = SCOPE_IDENTITY();
    END

    IF NOT EXISTS (SELECT 1 FROM game.game_rule_bindings WHERE game_id = @txGameId AND room_id IS NULL)
    BEGIN
        INSERT INTO game.game_rule_bindings(game_id, room_id, ruleset_id, odds_profile_id, created_at)
        VALUES (@txGameId, NULL, @txRuleId, @txOddsId, @now);
    END
END
GO

/* =========================
   BACCARAT default rules/odds
   ========================= */
DECLARE @bacGameId bigint = (SELECT TOP 1 id FROM game.games WHERE code = N'BACCARAT_01');
IF @bacGameId IS NOT NULL
BEGIN
    DECLARE @bacRuleId bigint = (
        SELECT TOP 1 id FROM game.game_rule_sets
        WHERE game_id = @bacGameId AND version = 1
        ORDER BY id DESC
    );
    IF @bacRuleId IS NULL
    BEGIN
        INSERT INTO game.game_rule_sets(game_id, version, config_json, is_active, created_at)
        VALUES (@bacGameId, 1, N'{
          "name":"Luật Baccarat 8 Deck",
          "engine":"BACCARAT_8_DECK_STANDARD",
          "shoeDecks":8,
          "naturalStop":true,
          "thirdCardRule":"STANDARD",
          "bettingSeconds":18,
          "lockedSeconds":2,
          "dealingSeconds":6,
          "settledSeconds":7
        }', 1, @now);
        SET @bacRuleId = SCOPE_IDENTITY();
    END

    DECLARE @bacOddsId bigint = (SELECT TOP 1 id FROM game.odds_profiles WHERE code = N'BACCARAT_STD');
    IF @bacOddsId IS NULL
    BEGIN
        INSERT INTO game.odds_profiles(code, name, params_json, is_active, created_at)
        VALUES (N'BACCARAT_STD', N'Baccarat odds chuẩn', N'{
          "PLAYER":2.0,
          "BANKER":1.95,
          "TIE":9.0,
          "PLAYER_PAIR":12.0,
          "BANKER_PAIR":12.0,
          "BIG":1.54,
          "SMALL":2.5,
          "P_DRAGON":31.0,
          "B_DRAGON":31.0,
          "odds":{
            "PLAYER":2.0,
            "BANKER":1.95,
            "TIE":9.0,
            "PLAYER_PAIR":12.0,
            "BANKER_PAIR":12.0,
            "BIG":1.54,
            "SMALL":2.5,
            "P_DRAGON":31.0,
            "B_DRAGON":31.0
          }
        }', 1, @now);
        SET @bacOddsId = SCOPE_IDENTITY();
    END

    IF NOT EXISTS (SELECT 1 FROM game.game_rule_bindings WHERE game_id = @bacGameId AND room_id IS NULL)
    BEGIN
        INSERT INTO game.game_rule_bindings(game_id, room_id, ruleset_id, odds_profile_id, created_at)
        VALUES (@bacGameId, NULL, @bacRuleId, @bacOddsId, @now);
    END
END
GO

/* =========================
   BẮN CÁ default rules/odds metadata
   ========================= */
DECLARE @fishGameId bigint = (SELECT TOP 1 id FROM game.games WHERE code = N'FISH_01');
IF @fishGameId IS NOT NULL
BEGIN
    DECLARE @fishRuleId bigint = (
        SELECT TOP 1 id FROM game.game_rule_sets
        WHERE game_id = @fishGameId AND version = 1
        ORDER BY id DESC
    );
    IF @fishRuleId IS NULL
    BEGIN
        INSERT INTO game.game_rule_sets(game_id, version, config_json, is_active, created_at)
        VALUES (@fishGameId, 1, N'{
          "name":"Luật Bắn Cá arcade",
          "engine":"FISH_ARCADE_ROOM",
          "targetSpawn":"ROOM_DYNAMIC",
          "bulletCost":"ROOM_BET_STEP",
          "skills":{"auto":true,"lockTarget":true,"freeze":true,"lightning":true,"drill":true},
          "jackpotTiers":["SPEED","MEGA","LUCKY"]
        }', 1, @now);
        SET @fishRuleId = SCOPE_IDENTITY();
    END

    DECLARE @fishOddsId bigint = (SELECT TOP 1 id FROM game.odds_profiles WHERE code = N'FISH_ARCADE_STD');
    IF @fishOddsId IS NULL
    BEGIN
        INSERT INTO game.odds_profiles(code, name, params_json, is_active, created_at)
        VALUES (N'FISH_ARCADE_STD', N'Bắn Cá odds chuẩn theo mục tiêu', N'{
          "rewardMode":"TARGET_MULTIPLIER",
          "note":"Payout lấy theo payoutMinMult/payoutMaxMult của từng fish target trong phòng.",
          "jackpotContributionRate":0.0
        }', 1, @now);
        SET @fishOddsId = SCOPE_IDENTITY();
    END

    IF NOT EXISTS (SELECT 1 FROM game.game_rule_bindings WHERE game_id = @fishGameId AND room_id IS NULL)
    BEGIN
        INSERT INTO game.game_rule_bindings(game_id, room_id, ruleset_id, odds_profile_id, created_at)
        VALUES (@fishGameId, NULL, @fishRuleId, @fishOddsId, @now);
    END
END
GO

/* ============================================================
   Example room-specific override:
   Copy this block, change @roomCode and odds_profile/ruleset if you want
   one room to use a different odds/rule package.
   ============================================================
-- DECLARE @roomCode nvarchar(50) = N'TX01';
-- DECLARE @gameCode nvarchar(50) = N'TAIXIU_01';
-- DECLARE @gameId bigint = (SELECT TOP 1 id FROM game.games WHERE code=@gameCode);
-- DECLARE @roomId bigint = (SELECT TOP 1 r.id FROM game.game_rooms r WHERE r.game_id=@gameId AND r.room_code=@roomCode);
-- DECLARE @rulesetId bigint = (SELECT TOP 1 id FROM game.game_rule_sets WHERE game_id=@gameId AND is_active=1 ORDER BY version DESC);
-- DECLARE @oddsProfileId bigint = (SELECT TOP 1 id FROM game.odds_profiles WHERE code=N'TAIXIU_STD_1985');
-- IF @gameId IS NOT NULL AND @roomId IS NOT NULL AND @rulesetId IS NOT NULL
-- BEGIN
--     IF EXISTS (SELECT 1 FROM game.game_rule_bindings WHERE game_id=@gameId AND room_id=@roomId)
--         UPDATE game.game_rule_bindings SET ruleset_id=@rulesetId, odds_profile_id=@oddsProfileId WHERE game_id=@gameId AND room_id=@roomId;
--     ELSE
--         INSERT INTO game.game_rule_bindings(game_id, room_id, ruleset_id, odds_profile_id, created_at)
--         VALUES (@gameId, @roomId, @rulesetId, @oddsProfileId, SYSUTCDATETIME());
-- END
-- GO
*/
