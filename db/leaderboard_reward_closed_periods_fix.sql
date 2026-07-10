USE [CasinoSimPlatform_Core];
GO

PRINT N'Patch: BXH rewards - process all closed periods and allow MONTHLY missions';
GO

IF EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'UX_mission_progress_unique' AND object_id = OBJECT_ID(N'promo.mission_progress'))
BEGIN
    DROP INDEX [UX_mission_progress_unique] ON [promo].[mission_progress];
END
GO

IF EXISTS (SELECT 1 FROM sys.check_constraints WHERE name = N'CK_missions_period' AND parent_object_id = OBJECT_ID(N'promo.missions'))
BEGIN
    ALTER TABLE [promo].[missions] DROP CONSTRAINT [CK_missions_period];
END
GO

ALTER TABLE [promo].[missions] WITH CHECK ADD CONSTRAINT [CK_missions_period]
CHECK ([period] IN (N'DAILY', N'WEEKLY', N'MONTHLY'));
GO

DECLARE @LeaderboardMissions TABLE (
    code nvarchar(50) NOT NULL,
    name nvarchar(150) NOT NULL,
    period nvarchar(10) NOT NULL,
    target_json nvarchar(max) NOT NULL,
    reward_chip bigint NOT NULL
);

INSERT INTO @LeaderboardMissions(code, name, period, target_json, reward_chip) VALUES
(N'LB_DAILY_TOP_1',     N'Thưởng BXH ngày - Top 1',      N'DAILY',   N'{"type":"LEADERBOARD_RANK","scope":"DAILY","rankFrom":1,"rankTo":1}', 30000),
(N'LB_DAILY_TOP_2',     N'Thưởng BXH ngày - Top 2',      N'DAILY',   N'{"type":"LEADERBOARD_RANK","scope":"DAILY","rankFrom":2,"rankTo":2}', 20000),
(N'LB_DAILY_TOP_3',     N'Thưởng BXH ngày - Top 3',      N'DAILY',   N'{"type":"LEADERBOARD_RANK","scope":"DAILY","rankFrom":3,"rankTo":3}', 10000),
(N'LB_DAILY_TOP_4_10',  N'Thưởng BXH ngày - Top 4-10',   N'DAILY',   N'{"type":"LEADERBOARD_RANK","scope":"DAILY","rankFrom":4,"rankTo":10}', 3000),
(N'LB_WEEKLY_TOP_1',    N'Thưởng BXH tuần - Top 1',      N'WEEKLY',  N'{"type":"LEADERBOARD_RANK","scope":"WEEKLY","rankFrom":1,"rankTo":1}', 100000),
(N'LB_WEEKLY_TOP_2',    N'Thưởng BXH tuần - Top 2',      N'WEEKLY',  N'{"type":"LEADERBOARD_RANK","scope":"WEEKLY","rankFrom":2,"rankTo":2}', 70000),
(N'LB_WEEKLY_TOP_3',    N'Thưởng BXH tuần - Top 3',      N'WEEKLY',  N'{"type":"LEADERBOARD_RANK","scope":"WEEKLY","rankFrom":3,"rankTo":3}', 50000),
(N'LB_WEEKLY_TOP_4_10', N'Thưởng BXH tuần - Top 4-10',   N'WEEKLY',  N'{"type":"LEADERBOARD_RANK","scope":"WEEKLY","rankFrom":4,"rankTo":10}', 10000),
(N'LB_MONTHLY_TOP_1',   N'Thưởng BXH tháng - Top 1',     N'MONTHLY', N'{"type":"LEADERBOARD_RANK","scope":"MONTHLY","rankFrom":1,"rankTo":1}', 500000),
(N'LB_MONTHLY_TOP_2',   N'Thưởng BXH tháng - Top 2',     N'MONTHLY', N'{"type":"LEADERBOARD_RANK","scope":"MONTHLY","rankFrom":2,"rankTo":2}', 300000),
(N'LB_MONTHLY_TOP_3',   N'Thưởng BXH tháng - Top 3',     N'MONTHLY', N'{"type":"LEADERBOARD_RANK","scope":"MONTHLY","rankFrom":3,"rankTo":3}', 200000),
(N'LB_MONTHLY_TOP_4_10',N'Thưởng BXH tháng - Top 4-10',  N'MONTHLY', N'{"type":"LEADERBOARD_RANK","scope":"MONTHLY","rankFrom":4,"rankTo":10}', 50000);

MERGE promo.missions AS target
USING @LeaderboardMissions AS src
ON target.code = src.code
WHEN MATCHED THEN
    UPDATE SET target.name = src.name,
               target.period = src.period,
               target.target_json = src.target_json,
               target.reward_chip = src.reward_chip,
               target.is_active = 1
WHEN NOT MATCHED THEN
    INSERT (code, name, thumbnail_url, banner_url, period, target_json, reward_chip, is_active)
    VALUES (src.code, src.name, NULL, NULL, src.period, src.target_json, src.reward_chip, 1);
GO

/*
   Tạo thưởng cho TẤT CẢ kỳ BXH đã kết thúc mà chưa có mission_progress.
   Dùng cho cả test ép period_end về quá khứ: chỉ cần chạy patch hoặc mở /me/rewards sau khi cập nhật code.
*/
DECLARE @TodayVN date = CAST(SWITCHOFFSET(SYSDATETIMEOFFSET(), '+07:00') AS date);

INSERT INTO promo.mission_progress (mission_id, user_id, progress_json, status, updated_at)
SELECT m.id,
       ranked.user_id,
       CONCAT(
            N'{"type":"LEADERBOARD_RANK",',
            N'"scope":"', ranked.scope, N'",',
            N'"periodStart":"', CONVERT(nvarchar(10), CAST(ranked.period_start AS date), 23), N'",',
            N'"periodEnd":"', CONVERT(nvarchar(10), DATEADD(day, -1, CAST(ranked.period_end AS date)), 23), N'",',
            N'"rank":', ranked.rank, N',',
            N'"score":', ranked.score, N',',
            N'"gameName":"Tổng hợp"}'
       ),
       N'COMPLETED',
       SYSUTCDATETIME()
FROM promo.missions m
INNER JOIN (
    SELECT agg.scope,
           agg.period_start,
           agg.period_end,
           agg.user_id,
           agg.score,
           agg.rank
    FROM (
        SELECT lb.scope,
               lb.period_start,
               lb.period_end,
               le.user_id,
               SUM(CAST(le.score AS bigint)) AS score,
               ROW_NUMBER() OVER (
                   PARTITION BY lb.scope, lb.period_start, lb.period_end
                   ORDER BY SUM(CAST(le.score AS bigint)) DESC, le.user_id ASC
               ) AS rank
        FROM game.leaderboards lb
        INNER JOIN game.leaderboard_entries le ON le.leaderboard_id = lb.id
        WHERE lb.scope IN (N'DAILY', N'WEEKLY', N'MONTHLY')
          AND lb.period_end <= @TodayVN
        GROUP BY lb.scope, lb.period_start, lb.period_end, le.user_id
    ) agg
    WHERE agg.rank <= 10 AND agg.score > 0
) ranked
  ON ranked.rank BETWEEN TRY_CONVERT(int, JSON_VALUE(m.target_json, '$.rankFrom'))
                      AND TRY_CONVERT(int, JSON_VALUE(m.target_json, '$.rankTo'))
WHERE m.is_active = 1
  AND JSON_VALUE(m.target_json, '$.type') = N'LEADERBOARD_RANK'
  AND JSON_VALUE(m.target_json, '$.scope') = ranked.scope
  AND NOT EXISTS (
        SELECT 1
        FROM promo.mission_progress mp
        WHERE mp.mission_id = m.id
          AND mp.user_id = ranked.user_id
          AND JSON_VALUE(mp.progress_json, '$.type') = N'LEADERBOARD_RANK'
          AND JSON_VALUE(mp.progress_json, '$.periodStart') = CONVERT(nvarchar(10), CAST(ranked.period_start AS date), 23)
          AND JSON_VALUE(mp.progress_json, '$.periodEnd') = CONVERT(nvarchar(10), DATEADD(day, -1, CAST(ranked.period_end AS date)), 23)
          AND JSON_VALUE(mp.progress_json, '$.gameName') = N'Tổng hợp'
  );
GO

SELECT TOP 50
    mp.id,
    mp.user_id,
    m.code,
    m.name,
    m.reward_chip,
    mp.status,
    JSON_VALUE(mp.progress_json, '$.scope') AS scope,
    JSON_VALUE(mp.progress_json, '$.periodStart') AS period_start,
    JSON_VALUE(mp.progress_json, '$.periodEnd') AS period_end,
    JSON_VALUE(mp.progress_json, '$.rank') AS rank_no,
    JSON_VALUE(mp.progress_json, '$.score') AS score
FROM promo.mission_progress mp
JOIN promo.missions m ON m.id = mp.mission_id
WHERE JSON_VALUE(m.target_json, '$.type') = N'LEADERBOARD_RANK'
ORDER BY mp.updated_at DESC, mp.id DESC;
GO
