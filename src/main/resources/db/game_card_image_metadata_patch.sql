USE [CasinoSimPlatform_Core];
GO

/*
  Patch: đồng bộ ảnh game + chuẩn hóa thông tin card game.
  Chạy patch này 1 lần sau khi import DB cũ nếu game.games.thumbnail_url/banner_url
  đang là noimage.png nhưng admin đã upload ảnh trong game.game_assets.
*/

UPDATE g
SET
    thumbnail_url = COALESCE(t.url, NULLIF(NULLIF(g.thumbnail_url, N''), N'noimage.png'), N'noimage.png'),
    banner_url    = COALESCE(b.url, NULLIF(NULLIF(g.banner_url, N''), N'noimage.png'), N'noimage.png'),
    min_bet       = CASE WHEN g.min_bet IS NULL OR g.min_bet <= 0 THEN 10 ELSE g.min_bet END,
    max_bet       = CASE
                        WHEN g.max_bet IS NULL OR g.max_bet <= 0 THEN 10000
                        WHEN g.max_bet <= CASE WHEN g.min_bet IS NULL OR g.min_bet <= 0 THEN 10 ELSE g.min_bet END
                            THEN CASE WHEN g.min_bet IS NULL OR g.min_bet <= 0 THEN 10 ELSE g.min_bet END * 100
                        ELSE g.max_bet
                    END,
    has_demo      = COALESCE(g.has_demo, 1),
    updated_at    = SYSUTCDATETIME()
FROM game.games g
OUTER APPLY (
    SELECT TOP 1 ga.url
    FROM game.game_assets ga
    WHERE ga.game_id = g.id
      AND ga.type = N'THUMBNAIL'
      AND NULLIF(ga.url, N'') IS NOT NULL
      AND ga.url <> N'noimage.png'
    ORDER BY ga.sort_order ASC, ga.id ASC
) t
OUTER APPLY (
    SELECT TOP 1 ga.url
    FROM game.game_assets ga
    WHERE ga.game_id = g.id
      AND ga.type = N'BANNER'
      AND NULLIF(ga.url, N'') IS NOT NULL
      AND ga.url <> N'noimage.png'
    ORDER BY ga.sort_order ASC, ga.id ASC
) b;
GO

SELECT
    id,
    code,
    name,
    thumbnail_url,
    banner_url,
    min_bet,
    max_bet,
    has_demo
FROM game.games
ORDER BY id;
GO
