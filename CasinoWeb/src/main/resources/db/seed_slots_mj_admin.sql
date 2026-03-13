/* ============================================================
   OPTIONAL: Admin-configurable ruleset seed for SLOTS_MJ_01
   - The current code runs a default ruleset in Java.
   - This script prepares DB-side config if you want Admin UI later.
   ============================================================ */

USE [CasinoSimPlatform];
GO

DECLARE @gameId bigint = (SELECT TOP 1 id FROM game.games WHERE code=N'SLOTS_MJ_01');
IF @gameId IS NULL
BEGIN
  RAISERROR('Game SLOTS_MJ_01 not found. Run base CasinoSimPlatform.sql first.', 16, 1);
  RETURN;
END

-- Create/Update ruleset JSON (for future Admin UI)
DECLARE @rulesetId bigint = (SELECT TOP 1 id FROM game.game_rule_sets WHERE game_id=@gameId AND is_active=1);

DECLARE @cfg nvarchar(max) = N'{
  "engine": "SLOTS_MAHJONG_WAYS",
  "grid": {"reels":5,"rows":4,"ways":2000},
  "wild": {"substitute": true, "pays": true},
  "scatter": {"trigger": 3, "baseFreeSpins": 10, "extraPerAdditional": 2},
  "cascade": true,
  "multipliers": {
    "base": [1,2,3,5],
    "freespin": [2,4,6,10]
  },
  "gold": {
    "enabled": true,
    "baseReels": [2,3,4],
    "baseProbability": 0.08,
    "freespinReel": 3,
    "winningGoldBecomesWildNextDrop": true
  },
  "paytable": {
    "FA":   {"3":10,"4":25,"5":50},
    "ZH":   {"3":8,"4":20,"5":40},
    "WAN":  {"3":5,"4":10,"5":15},
    "BAM3": {"3":3,"4":5,"5":12},
    "DOT2": {"3":1,"4":3,"5":6},
    "FRAME":{"3":6,"4":15,"5":30},
    "DOT5": {"3":3,"4":5,"5":12},
    "DOT3": {"3":2,"4":4,"5":10},
    "BAM1": {"3":1,"4":3,"5":6},
    "WILD": {"3":20,"4":50,"5":100}
  },
  "jackpot": {
    "rate": 0.02,
    "carryOverRate": 0.10,
    "hitProbability": 0.00025
  }
}';

IF @rulesetId IS NULL
BEGIN
  INSERT INTO game.game_rule_sets(game_id, version, config_json, is_active)
  VALUES (@gameId, 1, @cfg, 1);
END
ELSE
BEGIN
  UPDATE game.game_rule_sets SET config_json=@cfg, updated_at=SYSUTCDATETIME() WHERE id=@rulesetId;
END
GO

-- Ensure jackpot pool rate aligns with config (example: 2%)
UPDATE game.jackpot_pools
SET contribution_rate = 0.02, updated_at = SYSUTCDATETIME()
WHERE game_id = (SELECT TOP 1 id FROM game.games WHERE code=N'SLOTS_MJ_01');
GO
