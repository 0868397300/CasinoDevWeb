
GO
PRINT N'Patch: Leaderboard rewards use promo.missions + promo.mission_progress, no extra tables';
GO

USE [CasinoSimPlatform_Core];
GO

/* Cho phép cùng một user nhận thưởng BXH nhiều kỳ khác nhau.
   Index cũ (mission_id, user_id) chỉ phù hợp mission một lần, không phù hợp thưởng ngày/tuần/tháng lặp lại. */
IF EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'UX_mission_progress_unique' AND object_id = OBJECT_ID(N'promo.mission_progress'))
BEGIN
    DROP INDEX [UX_mission_progress_unique] ON [promo].[mission_progress];
END
GO

/*
  Thưởng BXH dùng bảng có sẵn:
  - game.leaderboards + game.leaderboard_entries: chỉ lưu điểm và hạng
  - promo.missions + promo.mission_progress: lưu thưởng BXH chờ nhận
  - wallet.wallet_ledger_entries: ghi lịch sử cộng CHIP khi bấm Nhận
*/

DECLARE @LeaderboardMissions TABLE (
    code nvarchar(50) NOT NULL,
    name nvarchar(150) NOT NULL,
    period nvarchar(10) NOT NULL,
    target_json nvarchar(max) NOT NULL,
    reward_chip bigint NOT NULL
);

INSERT INTO @LeaderboardMissions(code, name, period, target_json, reward_chip) VALUES
(N'LB_DAILY_TOP_1',   N'Thưởng BXH ngày - Top 1',    N'DAILY',   N'{"type":"LEADERBOARD_RANK","scope":"DAILY","rankFrom":1,"rankTo":1,"description":"Top 1 bảng xếp hạng ngày"}', 30000),
(N'LB_DAILY_TOP_2',   N'Thưởng BXH ngày - Top 2',    N'DAILY',   N'{"type":"LEADERBOARD_RANK","scope":"DAILY","rankFrom":2,"rankTo":2,"description":"Top 2 bảng xếp hạng ngày"}', 20000),
(N'LB_DAILY_TOP_3',   N'Thưởng BXH ngày - Top 3',    N'DAILY',   N'{"type":"LEADERBOARD_RANK","scope":"DAILY","rankFrom":3,"rankTo":3,"description":"Top 3 bảng xếp hạng ngày"}', 10000),
(N'LB_DAILY_TOP_4_10',N'Thưởng BXH ngày - Top 4-10', N'DAILY',   N'{"type":"LEADERBOARD_RANK","scope":"DAILY","rankFrom":4,"rankTo":10,"description":"Top 4 đến Top 10 bảng xếp hạng ngày"}', 3000),
(N'LB_WEEKLY_TOP_1',   N'Thưởng BXH tuần - Top 1',    N'WEEKLY',  N'{"type":"LEADERBOARD_RANK","scope":"WEEKLY","rankFrom":1,"rankTo":1,"description":"Top 1 bảng xếp hạng tuần"}', 100000),
(N'LB_WEEKLY_TOP_2',   N'Thưởng BXH tuần - Top 2',    N'WEEKLY',  N'{"type":"LEADERBOARD_RANK","scope":"WEEKLY","rankFrom":2,"rankTo":2,"description":"Top 2 bảng xếp hạng tuần"}', 70000),
(N'LB_WEEKLY_TOP_3',   N'Thưởng BXH tuần - Top 3',    N'WEEKLY',  N'{"type":"LEADERBOARD_RANK","scope":"WEEKLY","rankFrom":3,"rankTo":3,"description":"Top 3 bảng xếp hạng tuần"}', 50000),
(N'LB_WEEKLY_TOP_4_10',N'Thưởng BXH tuần - Top 4-10', N'WEEKLY',  N'{"type":"LEADERBOARD_RANK","scope":"WEEKLY","rankFrom":4,"rankTo":10,"description":"Top 4 đến Top 10 bảng xếp hạng tuần"}', 10000),
(N'LB_MONTHLY_TOP_1',   N'Thưởng BXH tháng - Top 1',    N'MONTHLY', N'{"type":"LEADERBOARD_RANK","scope":"MONTHLY","rankFrom":1,"rankTo":1,"description":"Top 1 bảng xếp hạng tháng"}', 500000),
(N'LB_MONTHLY_TOP_2',   N'Thưởng BXH tháng - Top 2',    N'MONTHLY', N'{"type":"LEADERBOARD_RANK","scope":"MONTHLY","rankFrom":2,"rankTo":2,"description":"Top 2 bảng xếp hạng tháng"}', 300000),
(N'LB_MONTHLY_TOP_3',   N'Thưởng BXH tháng - Top 3',    N'MONTHLY', N'{"type":"LEADERBOARD_RANK","scope":"MONTHLY","rankFrom":3,"rankTo":3,"description":"Top 3 bảng xếp hạng tháng"}', 200000),
(N'LB_MONTHLY_TOP_4_10',N'Thưởng BXH tháng - Top 4-10', N'MONTHLY', N'{"type":"LEADERBOARD_RANK","scope":"MONTHLY","rankFrom":4,"rankTo":10,"description":"Top 4 đến Top 10 bảng xếp hạng tháng"}', 50000);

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

/* Seed lại BXH hiện tại và kỳ đã kết thúc từ History DB nếu History DB đã tồn tại. */
IF DB_ID(N'CasinoSimPlatform_History') IS NOT NULL
BEGIN
    DECLARE @Scope nvarchar(20), @Start date, @End date, @GameId bigint, @LeaderboardId bigint;
    DECLARE @Periods TABLE(scope nvarchar(20), start_date date, end_date date);

    INSERT INTO @Periods(scope, start_date, end_date) VALUES
    (N'DAILY',   CAST(GETDATE() AS date), DATEADD(day, 1, CAST(GETDATE() AS date))),
    (N'DAILY',   DATEADD(day, -1, CAST(GETDATE() AS date)), CAST(GETDATE() AS date)),
    (N'WEEKLY',  DATEADD(day, 1 - DATEPART(weekday, CAST(GETDATE() AS date)), CAST(GETDATE() AS date)), DATEADD(day, 8 - DATEPART(weekday, CAST(GETDATE() AS date)), CAST(GETDATE() AS date))),
    (N'WEEKLY',  DATEADD(day, 1 - DATEPART(weekday, CAST(GETDATE() AS date)) - 7, CAST(GETDATE() AS date)), DATEADD(day, 1 - DATEPART(weekday, CAST(GETDATE() AS date)), CAST(GETDATE() AS date))),
    (N'MONTHLY', DATEFROMPARTS(YEAR(GETDATE()), MONTH(GETDATE()), 1), DATEADD(month, 1, DATEFROMPARTS(YEAR(GETDATE()), MONTH(GETDATE()), 1))),
    (N'MONTHLY', DATEADD(month, -1, DATEFROMPARTS(YEAR(GETDATE()), MONTH(GETDATE()), 1)), DATEFROMPARTS(YEAR(GETDATE()), MONTH(GETDATE()), 1));

    DECLARE period_cursor CURSOR LOCAL FAST_FORWARD FOR
        SELECT scope, start_date, end_date FROM @Periods;
    OPEN period_cursor;
    FETCH NEXT FROM period_cursor INTO @Scope, @Start, @End;
    WHILE @@FETCH_STATUS = 0
    BEGIN
        DECLARE game_cursor CURSOR LOCAL FAST_FORWARD FOR
            SELECT DISTINCT gr.game_id
            FROM [CasinoSimPlatform_History].[game].[game_rounds] gr
            INNER JOIN [CasinoSimPlatform_History].[game].[bets] b ON b.round_id = gr.id
            INNER JOIN [CasinoSimPlatform_History].[game].[bet_items] bi ON bi.bet_id = b.id
            INNER JOIN [CasinoSimPlatform_Core].[game].[games] g ON g.id = gr.game_id
            WHERE b.placed_at >= @Start AND b.placed_at < @End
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
                  AND b.placed_at >= @Start AND b.placed_at < @End
                GROUP BY b.user_id
            ) ranked
            WHERE ranked.score > 0;

            SET @LeaderboardId = NULL;
            FETCH NEXT FROM game_cursor INTO @GameId;
        END
        CLOSE game_cursor;
        DEALLOCATE game_cursor;

        FETCH NEXT FROM period_cursor INTO @Scope, @Start, @End;
    END
    CLOSE period_cursor;
    DEALLOCATE period_cursor;
END
GO
