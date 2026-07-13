USE [CasinoSimPlatform_Core]
GO

/* ============================================================
   GAME TAG FILTER PATCH
   - Bổ sung dữ liệu tag mẫu để kiểm tra giao diện lọc
   - Không tạo lại bảng nếu bảng đã tồn tại
   - Chạy nhiều lần không bị trùng dữ liệu
   ============================================================ */

IF OBJECT_ID(N'game.game_tags', N'U') IS NULL
    THROW 51000, N'Không tìm thấy bảng game.game_tags.', 1;
GO

IF OBJECT_ID(N'game.game_tag_map', N'U') IS NULL
    THROW 51001, N'Không tìm thấy bảng game.game_tag_map.', 1;
GO

MERGE game.game_tags AS target
USING (VALUES
    (N'HOT',     N'Hot',     1),
    (N'NEW',     N'Mới',     1),
    (N'JACKPOT', N'Jackpot', 1)
) AS source(code, name, active)
ON UPPER(LTRIM(RTRIM(target.code))) = source.code
WHEN MATCHED THEN
    UPDATE SET target.active = 1,
               target.name = CASE WHEN NULLIF(LTRIM(RTRIM(target.name)), N'') IS NULL
                                  THEN source.name ELSE target.name END
WHEN NOT MATCHED THEN
    INSERT(code, name, active)
    VALUES(source.code, source.name, source.active);
GO

DECLARE @HotTagId BIGINT = (
    SELECT TOP 1 id FROM game.game_tags WHERE UPPER(LTRIM(RTRIM(code))) = N'HOT'
);
DECLARE @NewTagId BIGINT = (
    SELECT TOP 1 id FROM game.game_tags WHERE UPPER(LTRIM(RTRIM(code))) = N'NEW'
);
DECLARE @JackpotTagId BIGINT = (
    SELECT TOP 1 id FROM game.game_tags WHERE UPPER(LTRIM(RTRIM(code))) = N'JACKPOT'
);

-- Dữ liệu mẫu để vừa chạy xong là thấy ngay tab HOT.
INSERT INTO game.game_tag_map(game_id, tag_id)
SELECT g.id, @HotTagId
FROM game.games g
WHERE @HotTagId IS NOT NULL
  AND g.status = N'ACTIVE'
  AND g.code IN (N'BACCARAT_01', N'TAIXIU_01', N'SLOTS_MJ_01', N'QC_01')
  AND NOT EXISTS (
      SELECT 1 FROM game.game_tag_map m
      WHERE m.game_id = g.id AND m.tag_id = @HotTagId
  );

-- Dữ liệu mẫu cho tab MỚI.
INSERT INTO game.game_tag_map(game_id, tag_id)
SELECT g.id, @NewTagId
FROM game.games g
WHERE @NewTagId IS NOT NULL
  AND g.status = N'ACTIVE'
  AND g.code IN (N'QC_01', N'HILO_DT_01', N'FISH_01', N'PLINKO_DT_01', N'CRASH_01')
  AND NOT EXISTS (
      SELECT 1 FROM game.game_tag_map m
      WHERE m.game_id = g.id AND m.tag_id = @NewTagId
  );

-- Game có jackpot pool sẽ tự được gắn tag JACKPOT.
IF OBJECT_ID(N'game.jackpot_pools', N'U') IS NOT NULL
BEGIN
    INSERT INTO game.game_tag_map(game_id, tag_id)
    SELECT DISTINCT jp.game_id, @JackpotTagId
    FROM game.jackpot_pools jp
    JOIN game.games g ON g.id = jp.game_id AND g.status = N'ACTIVE'
    WHERE @JackpotTagId IS NOT NULL
      AND NOT EXISTS (
          SELECT 1 FROM game.game_tag_map m
          WHERE m.game_id = jp.game_id AND m.tag_id = @JackpotTagId
      );
END;
GO

IF NOT EXISTS (
    SELECT 1
    FROM sys.indexes
    WHERE object_id = OBJECT_ID(N'game.game_tag_map')
      AND name = N'IX_game_tag_map_tag_id_game_id'
)
BEGIN
    CREATE NONCLUSTERED INDEX IX_game_tag_map_tag_id_game_id
        ON game.game_tag_map(tag_id, game_id);
END;
GO

IF NOT EXISTS (
    SELECT 1
    FROM sys.indexes
    WHERE object_id = OBJECT_ID(N'game.game_tags')
      AND name = N'IX_game_tags_active_code'
)
BEGIN
    CREATE NONCLUSTERED INDEX IX_game_tags_active_code
        ON game.game_tags(active, code)
        INCLUDE(name);
END;
GO

SELECT t.id, t.code, t.name, t.active, COUNT(m.game_id) AS game_count
FROM game.game_tags t
LEFT JOIN game.game_tag_map m ON m.tag_id = t.id
GROUP BY t.id, t.code, t.name, t.active
ORDER BY t.id;
GO
