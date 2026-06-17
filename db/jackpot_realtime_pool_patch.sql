USE CasinoSimPlatform_Core;
GO

/*
  Jackpot realtime pool patch
  - Bảo đảm mỗi game ACTIVE thuộc category SLOTS có một dòng game.jackpot_pools.
  - Không ghi đè pool đang có dữ liệu thật.
  - contribution_rate = 1%: mỗi lượt cược sẽ trích vào hũ theo backend hiện tại.
*/

INSERT INTO game.jackpot_pools (game_id, pool_balance, contribution_rate)
SELECT
    g.id,
    0,
    CAST(0.010000 AS decimal(18,6))
FROM game.games g
JOIN game.game_categories c ON c.id = g.category_id
WHERE g.status = N'ACTIVE'
  AND c.code = N'SLOTS'
  AND NOT EXISTS (
      SELECT 1
      FROM game.jackpot_pools jp
      WHERE jp.game_id = g.id
  );
GO

UPDATE jp
SET contribution_rate = CAST(0.010000 AS decimal(18,6)),
    updated_at = SYSUTCDATETIME()
FROM game.jackpot_pools jp
JOIN game.games g ON g.id = jp.game_id
JOIN game.game_categories c ON c.id = g.category_id
WHERE c.code = N'SLOTS'
  AND (jp.contribution_rate IS NULL OR jp.contribution_rate <= 0);
GO
