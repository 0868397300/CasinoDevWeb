GO
PRINT N'Patch: Fix leaderboard period reset/reward by Vietnam time';
GO

USE [CasinoSimPlatform_Core];
GO

/*
  BXH tính theo giờ Việt Nam:
  - DAILY: 00:00 hôm nay -> 00:00 ngày mai
  - WEEKLY: thứ 2 00:00 -> thứ 2 tuần sau 00:00
  - MONTHLY: ngày 1 00:00 -> ngày 1 tháng sau 00:00
  History DB đang lưu SYSUTCDATETIME(), nên query History phải đổi mốc giờ VN về UTC.
*/

IF EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'UX_mission_progress_unique' AND object_id = OBJECT_ID(N'promo.mission_progress'))
BEGIN
    DROP INDEX [UX_mission_progress_unique] ON [promo].[mission_progress];
END
GO

DECLARE @LeaderboardMissions TABLE (
    code nvarchar(50) NOT NULL,
    name nvarchar(150) NOT NULL,
    period nvarchar(10) NOT NULL,
    target_json nvarchar(max) NOT NULL,
    reward_chip bigint NOT NULL
);

INSERT INTO @LeaderboardMissions(code, name, period, target_json, reward_chip) VALUES
(N'LB_DAILY_TOP_1',    N'Thưởng BXH ngày - Top 1',     N'DAILY',   N'{"type":"LEADERBOARD_RANK","scope":"DAILY","rankFrom":1,"rankTo":1}', 30000),
(N'LB_DAILY_TOP_2',    N'Thưởng BXH ngày - Top 2',     N'DAILY',   N'{"type":"LEADERBOARD_RANK","scope":"DAILY","rankFrom":2,"rankTo":2}', 20000),
(N'LB_DAILY_TOP_3',    N'Thưởng BXH ngày - Top 3',     N'DAILY',   N'{"type":"LEADERBOARD_RANK","scope":"DAILY","rankFrom":3,"rankTo":3}', 10000),
(N'LB_DAILY_TOP_4_10', N'Thưởng BXH ngày - Top 4-10',  N'DAILY',   N'{"type":"LEADERBOARD_RANK","scope":"DAILY","rankFrom":4,"rankTo":10}', 3000),
(N'LB_WEEKLY_TOP_1',    N'Thưởng BXH tuần - Top 1',    N'WEEKLY',  N'{"type":"LEADERBOARD_RANK","scope":"WEEKLY","rankFrom":1,"rankTo":1}', 100000),
(N'LB_WEEKLY_TOP_2',    N'Thưởng BXH tuần - Top 2',    N'WEEKLY',  N'{"type":"LEADERBOARD_RANK","scope":"WEEKLY","rankFrom":2,"rankTo":2}', 70000),
(N'LB_WEEKLY_TOP_3',    N'Thưởng BXH tuần - Top 3',    N'WEEKLY',  N'{"type":"LEADERBOARD_RANK","scope":"WEEKLY","rankFrom":3,"rankTo":3}', 50000),
(N'LB_WEEKLY_TOP_4_10', N'Thưởng BXH tuần - Top 4-10', N'WEEKLY',  N'{"type":"LEADERBOARD_RANK","scope":"WEEKLY","rankFrom":4,"rankTo":10}', 10000),
(N'LB_MONTHLY_TOP_1',    N'Thưởng BXH tháng - Top 1',    N'MONTHLY', N'{"type":"LEADERBOARD_RANK","scope":"MONTHLY","rankFrom":1,"rankTo":1}', 500000),
(N'LB_MONTHLY_TOP_2',    N'Thưởng BXH tháng - Top 2',    N'MONTHLY', N'{"type":"LEADERBOARD_RANK","scope":"MONTHLY","rankFrom":2,"rankTo":2}', 300000),
(N'LB_MONTHLY_TOP_3',    N'Thưởng BXH tháng - Top 3',    N'MONTHLY', N'{"type":"LEADERBOARD_RANK","scope":"MONTHLY","rankFrom":3,"rankTo":3}', 200000),
(N'LB_MONTHLY_TOP_4_10', N'Thưởng BXH tháng - Top 4-10', N'MONTHLY', N'{"type":"LEADERBOARD_RANK","scope":"MONTHLY","rankFrom":4,"rankTo":10}', 50000);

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

IF DB_ID(N'CasinoSimPlatform_History') IS NOT NULL
BEGIN
    SET DATEFIRST 1; -- Monday = 1

    DECLARE @Today date = CAST(SWITCHOFFSET(SYSDATETIMEOFFSET(), '+07:00') AS date);
    DECLARE @ThisWeekStart date = DATEADD(day, 1 - DATEPART(weekday, @Today), @Today);
    DECLARE @ThisMonthStart date = DATEFROMPARTS(YEAR(@Today), MONTH(@Today), 1);

    DECLARE @Periods TABLE(scope nvarchar(20), start_date date, end_date date, is_closed bit);
    INSERT INTO @Periods(scope, start_date, end_date, is_closed) VALUES
    (N'DAILY',   @Today, DATEADD(day, 1, @Today), 0),
    (N'DAILY',   DATEADD(day, -1, @Today), @Today, 1),
    (N'WEEKLY',  @ThisWeekStart, DATEADD(day, 7, @ThisWeekStart), 0),
    (N'WEEKLY',  DATEADD(day, -7, @ThisWeekStart), @ThisWeekStart, 1),
    (N'MONTHLY', @ThisMonthStart, DATEADD(month, 1, @ThisMonthStart), 0),
    (N'MONTHLY', DATEADD(month, -1, @ThisMonthStart), @ThisMonthStart, 1);

    DECLARE @Scope nvarchar(20), @Start date, @End date, @Closed bit;
    DECLARE @FromUtc datetime2(7), @ToUtc datetime2(7), @GameId bigint, @LeaderboardId bigint;

    DECLARE period_cursor CURSOR LOCAL FAST_FORWARD FOR
        SELECT scope, start_date, end_date, is_closed FROM @Periods;
    OPEN period_cursor;
    FETCH NEXT FROM period_cursor INTO @Scope, @Start, @End, @Closed;

    WHILE @@FETCH_STATUS = 0
    BEGIN
        SET @FromUtc = DATEADD(hour, -7, CAST(@Start AS datetime2(7)));
        SET @ToUtc = DATEADD(hour, -7, CAST(@End AS datetime2(7)));

        DECLARE game_cursor CURSOR LOCAL FAST_FORWARD FOR
            SELECT DISTINCT gr.game_id
            FROM [CasinoSimPlatform_History].[game].[game_rounds] gr
            INNER JOIN [CasinoSimPlatform_History].[game].[bets] b ON b.round_id = gr.id
            INNER JOIN [CasinoSimPlatform_History].[game].[bet_items] bi ON bi.bet_id = b.id
            INNER JOIN [CasinoSimPlatform_Core].[game].[games] g ON g.id = gr.game_id
            WHERE b.placed_at >= @FromUtc AND b.placed_at < @ToUtc
              AND ISNULL(b.status, N'') <> N'CANCELED'
              AND CAST(ISNULL(bi.payout, 0) AS bigint) > CAST(ISNULL(bi.stake, 0) AS bigint);

        OPEN game_cursor;
        FETCH NEXT FROM game_cursor INTO @GameId;
        WHILE @@FETCH_STATUS = 0
        BEGIN
            SELECT TOP 1 @LeaderboardId = id
            FROM game.leaderboards
            WHERE scope = @Scope AND game_id = @GameId AND period_start = @Start AND period_end = @End
            ORDER BY id DESC;

            IF @LeaderboardId IS NULL
            BEGIN
                INSERT INTO game.leaderboards(scope, game_id, period_start, period_end)
                VALUES(@Scope, @GameId, @Start, @End);
                SET @LeaderboardId = SCOPE_IDENTITY();
            END

            DELETE FROM game.leaderboard_entries WHERE leaderboard_id = @LeaderboardId;

            INSERT INTO game.leaderboard_entries(leaderboard_id, user_id, score, rank)
            SELECT @LeaderboardId, ranked.user_id, ranked.score, ranked.rank
            FROM (
                SELECT b.user_id,
                       SUM(CASE
                               WHEN CAST(ISNULL(bi.payout, 0) AS bigint) > CAST(ISNULL(bi.stake, 0) AS bigint)
                               THEN CAST(ISNULL(bi.payout, 0) AS bigint) - CAST(ISNULL(bi.stake, 0) AS bigint)
                               ELSE 0
                           END) AS score,
                       ROW_NUMBER() OVER (ORDER BY SUM(CASE
                               WHEN CAST(ISNULL(bi.payout, 0) AS bigint) > CAST(ISNULL(bi.stake, 0) AS bigint)
                               THEN CAST(ISNULL(bi.payout, 0) AS bigint) - CAST(ISNULL(bi.stake, 0) AS bigint)
                               ELSE 0
                           END) DESC, b.user_id ASC) AS rank
                FROM [CasinoSimPlatform_History].[game].[bets] b
                INNER JOIN [CasinoSimPlatform_History].[game].[bet_items] bi ON bi.bet_id = b.id
                INNER JOIN [CasinoSimPlatform_History].[game].[game_rounds] gr ON gr.id = b.round_id
                WHERE gr.game_id = @GameId
                  AND ISNULL(b.status, N'') <> N'CANCELED'
                  AND b.placed_at >= @FromUtc AND b.placed_at < @ToUtc
                GROUP BY b.user_id
            ) ranked
            WHERE ranked.score > 0;

            SET @LeaderboardId = NULL;
            FETCH NEXT FROM game_cursor INTO @GameId;
        END
        CLOSE game_cursor;
        DEALLOCATE game_cursor;

        -- Tạo thưởng chờ nhận cho kỳ đã kết thúc, dùng promo.mission_progress.
        IF @Closed = 1
        BEGIN
            INSERT INTO promo.mission_progress (mission_id, user_id, progress_json, status, updated_at)
            SELECT m.id,
                   ranked.user_id,
                   CONCAT(
                        N'{"type":"LEADERBOARD_RANK",',
                        N'"scope":"', @Scope, N'",',
                        N'"periodStart":"', CONVERT(nvarchar(10), @Start, 23), N'",',
                        N'"periodEnd":"', CONVERT(nvarchar(10), DATEADD(day, -1, @End), 23), N'",',
                        N'"rank":', ranked.rank, N',',
                        N'"score":', ranked.score, N',',
                        N'"gameName":"Tổng hợp"}'
                   ),
                   N'COMPLETED',
                   SYSUTCDATETIME()
            FROM promo.missions m
            INNER JOIN (
                SELECT agg.user_id,
                       agg.rank,
                       agg.score
                FROM (
                    SELECT le.user_id,
                           SUM(CAST(le.score AS bigint)) AS score,
                           ROW_NUMBER() OVER (ORDER BY SUM(CAST(le.score AS bigint)) DESC, le.user_id ASC) AS rank
                    FROM game.leaderboards lb
                    INNER JOIN game.leaderboard_entries le ON le.leaderboard_id = lb.id
                    WHERE lb.scope = @Scope
                      AND lb.period_start = @Start
                      AND lb.period_end = @End
                    GROUP BY le.user_id
                ) agg
                WHERE agg.rank <= 10
            ) ranked ON ranked.rank BETWEEN TRY_CONVERT(int, JSON_VALUE(m.target_json, '$.rankFrom'))
                                         AND TRY_CONVERT(int, JSON_VALUE(m.target_json, '$.rankTo'))
            WHERE m.is_active = 1
              AND JSON_VALUE(m.target_json, '$.type') = N'LEADERBOARD_RANK'
              AND JSON_VALUE(m.target_json, '$.scope') = @Scope
              AND NOT EXISTS (
                    SELECT 1
                    FROM promo.mission_progress mp
                    WHERE mp.mission_id = m.id
                      AND mp.user_id = ranked.user_id
                      AND JSON_VALUE(mp.progress_json, '$.type') = N'LEADERBOARD_RANK'
                      AND JSON_VALUE(mp.progress_json, '$.periodStart') = CONVERT(nvarchar(10), @Start, 23)
                      AND JSON_VALUE(mp.progress_json, '$.periodEnd') = CONVERT(nvarchar(10), DATEADD(day, -1, @End), 23)
                      AND JSON_VALUE(mp.progress_json, '$.gameName') = N'Tổng hợp'
              );
        END

        FETCH NEXT FROM period_cursor INTO @Scope, @Start, @End, @Closed;
    END
    CLOSE period_cursor;
    DEALLOCATE period_cursor;
END
GO
