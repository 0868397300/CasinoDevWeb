

/* ============================================================================
   DYNAMIC RULES / ODDS - GROUP 3 SLOT GAMES
   Games:
   - SLOTS_MJ_01: Đường mạt chược
   - QC_01: Quyết chiến 3600 ways
   Purpose:
   - Split game rules into game.game_rule_sets
   - Split payout/odds math into game.odds_profiles
   - Bind each game to the right ruleset + odds profile via game.game_rule_bindings
   ============================================================================ */
USE [CasinoSimPlatform_Core]
GO

DECLARE @now_g3 datetime2(3) = SYSUTCDATETIME();

/* ---------- Odds profiles: SLOTS_MJ_01 ---------- */
DECLARE @slotsOdds nvarchar(max) = N'{
  "profileType":"SLOT_WAYS_PAYOUT",
  "payDivisor":10,
  "jackpotChance":0.00025,
  "paytable":{
    "FA":[0,0,0,9,14,20],
    "ZH":[0,0,0,8,12,17],
    "WAN":[0,0,0,5,8,12],
    "BAM3":[0,0,0,4,7,11],
    "DOT2":[0,0,0,1,2,4],
    "FRAME":[0,0,0,7,11,16],
    "DOT5":[0,0,0,4,6,10],
    "DOT3":[0,0,0,3,5,8],
    "BAM1":[0,0,0,2,3,5],
    "WILD":[0,0,0,10,16,24]
  },
  "scatterPay":{"3":4,"4":10,"5":20},
  "symbolWeights":{
    "FA":7,"ZH":8,"WAN":10,"BAM3":11,"DOT2":13,
    "FRAME":10,"DOT5":14,"DOT3":16,"BAM1":18,
    "WILD":3,"SCATTER":2
  }
}';

IF EXISTS (SELECT 1 FROM game.odds_profiles WHERE code=N'SLOTS_MJ_DYNAMIC_STD')
    UPDATE game.odds_profiles
    SET name=N'Đường mạt chược - Dynamic chuẩn', params_json=@slotsOdds, is_active=1
    WHERE code=N'SLOTS_MJ_DYNAMIC_STD';
ELSE
    INSERT INTO game.odds_profiles(code,name,params_json,is_active,created_at)
    VALUES(N'SLOTS_MJ_DYNAMIC_STD',N'Đường mạt chược - Dynamic chuẩn',@slotsOdds,1,@now_g3);
GO

/* ---------- Odds profiles: QC_01 ---------- */
DECLARE @now_g3_qc datetime2(3) = SYSUTCDATETIME();
DECLARE @qcOdds nvarchar(max) = N'{
  "profileType":"SLOT_3600_WAYS_PAYOUT",
  "payDiv":10,
  "jackpotChance":0.00025,
  "payTable":{
    "BANDIT":[0,0,0,8,12,18],
    "PISTOL":[0,0,0,6,9,14],
    "HAT":[0,0,0,4,7,11],
    "WHISKEY":[0,0,0,4,7,11],
    "GOLD":[0,0,0,7,11,16],
    "GEM":[0,0,0,9,14,21],
    "CACTUS":[0,0,0,4,6,10],
    "HORSE":[0,0,0,6,9,14],
    "A":[0,0,0,2,4,6],
    "K":[0,0,0,3,5,8],
    "Q":[0,0,0,2,4,6],
    "J":[0,0,0,1,2,4]
  },
  "symbolWeights":{
    "A":18,"K":18,"Q":18,"J":18,
    "HAT":10,"WHISKEY":10,"PISTOL":8,"BANDIT":8,
    "GOLD":8,"GEM":7,"CACTUS":10,"HORSE":8,
    "WILD":4,"SCATTER":3
  }
}';

IF EXISTS (SELECT 1 FROM game.odds_profiles WHERE code=N'QC_DYNAMIC_3600_STD')
    UPDATE game.odds_profiles
    SET name=N'Quyết chiến 3600 ways - Dynamic chuẩn', params_json=@qcOdds, is_active=1
    WHERE code=N'QC_DYNAMIC_3600_STD';
ELSE
    INSERT INTO game.odds_profiles(code,name,params_json,is_active,created_at)
    VALUES(N'QC_DYNAMIC_3600_STD',N'Quyết chiến 3600 ways - Dynamic chuẩn',@qcOdds,1,@now_g3_qc);
GO

/* ---------- Rule set: SLOTS_MJ_01 ---------- */
DECLARE @now_g3_rs1 datetime2(3) = SYSUTCDATETIME();
DECLARE @slotsGameId bigint = (SELECT TOP 1 id FROM game.games WHERE code=N'SLOTS_MJ_01');
DECLARE @slotsRule nvarchar(max) = N'{
  "engine":"SLOTS_MAHJONG_DYNAMIC",
  "reels":5,
  "rows":5,
  "ways":3125,
  "minBet":1,
  "maxBet":40000,
  "buyFeatureCostX":75,
  "baseMultiplierLadder":[1,2,3,5],
  "freeMultiplierLadder":[2,4,6,10],
  "baseGoldChance":0.08,
  "buyScatterBiasChance":0.55,
  "maxCascades":20,
  "freeSpinAwards":{"3":10,"4":12,"5":14},
  "freeSpinRetriggerAwards":{"3":5,"4":7,"5":9},
  "note":"Luật động cho Đường mạt chược. Payout table nằm trong game.odds_profiles."
}';

IF @slotsGameId IS NOT NULL
BEGIN
    IF EXISTS (SELECT 1 FROM game.game_rule_sets WHERE game_id=@slotsGameId AND version=10)
        UPDATE game.game_rule_sets SET config_json=@slotsRule, is_active=1 WHERE game_id=@slotsGameId AND version=10;
    ELSE
        INSERT INTO game.game_rule_sets(game_id,version,config_json,is_active,created_at)
        VALUES(@slotsGameId,10,@slotsRule,1,@now_g3_rs1);
END
GO

/* ---------- Rule set: QC_01 ---------- */
DECLARE @now_g3_rs2 datetime2(3) = SYSUTCDATETIME();
DECLARE @qcGameId bigint = (SELECT TOP 1 id FROM game.games WHERE code=N'QC_01');
DECLARE @qcRule nvarchar(max) = N'{
  "engine":"QC_RNG_3600_DYNAMIC",
  "rows":6,
  "cols":5,
  "colHeights":[6,5,6,5,4],
  "ways":3600,
  "cascade":true,
  "minBet":1,
  "maxBet":40000,
  "buyFeatureCostX":50,
  "freeSpinStartMultiplier":8,
  "scatterAwards":{"3":10,"4":15,"5":20},
  "maxMultiplier":1024,
  "maxWinX":5000,
  "maxCascades":20,
  "note":"Luật động cho Quyết chiến. Pay table nằm trong game.odds_profiles."
}';

IF @qcGameId IS NOT NULL
BEGIN
    IF EXISTS (SELECT 1 FROM game.game_rule_sets WHERE game_id=@qcGameId AND version=10)
        UPDATE game.game_rule_sets SET config_json=@qcRule, is_active=1 WHERE game_id=@qcGameId AND version=10;
    ELSE
        INSERT INTO game.game_rule_sets(game_id,version,config_json,is_active,created_at)
        VALUES(@qcGameId,10,@qcRule,1,@now_g3_rs2);
END
GO

/* ---------- Bind ruleset + odds profile to group 3 games ---------- */
DECLARE @now_g3_bind datetime2(3) = SYSUTCDATETIME();
DECLARE @g bigint, @rs bigint, @op bigint;

DECLARE cur_g3 CURSOR LOCAL FAST_FORWARD FOR
SELECT g.id, rs.id, op.id
FROM (VALUES
    (N'SLOTS_MJ_01', N'SLOTS_MJ_DYNAMIC_STD'),
    (N'QC_01',       N'QC_DYNAMIC_3600_STD')
) v(game_code, odds_code)
JOIN game.games g ON g.code = v.game_code
JOIN game.game_rule_sets rs ON rs.game_id = g.id AND rs.version = 10 AND ISNULL(rs.is_active, 0) = 1
JOIN game.odds_profiles op ON op.code = v.odds_code AND ISNULL(op.is_active, 0) = 1;

OPEN cur_g3;
FETCH NEXT FROM cur_g3 INTO @g, @rs, @op;
WHILE @@FETCH_STATUS = 0
BEGIN
    IF EXISTS (SELECT 1 FROM game.game_rule_bindings WHERE game_id=@g AND room_id IS NULL)
        UPDATE game.game_rule_bindings
        SET ruleset_id=@rs, odds_profile_id=@op
        WHERE game_id=@g AND room_id IS NULL;
    ELSE
        INSERT INTO game.game_rule_bindings(game_id,room_id,ruleset_id,odds_profile_id,created_at)
        VALUES(@g,NULL,@rs,@op,@now_g3_bind);
    FETCH NEXT FROM cur_g3 INTO @g, @rs, @op;
END
CLOSE cur_g3;
DEALLOCATE cur_g3;
GO

SELECT g.code AS game_code,
       r.room_code,
       rs.version AS ruleset_version,
       op.code AS odds_code,
       op.name AS odds_name
FROM game.game_rule_bindings b
JOIN game.games g ON g.id = b.game_id
LEFT JOIN game.game_rooms r ON r.id = b.room_id
JOIN game.game_rule_sets rs ON rs.id = b.ruleset_id
LEFT JOIN game.odds_profiles op ON op.id = b.odds_profile_id
WHERE g.code IN (N'SLOTS_MJ_01',N'QC_01')
ORDER BY g.code, r.room_code;
GO
