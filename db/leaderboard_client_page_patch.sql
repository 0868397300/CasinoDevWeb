USE CasinoSimPlatform_Core;
GO

/*
  Patch hỗ trợ trang Client Leaderboard:
  - Đọc game.leaderboards theo scope DAILY/WEEKLY/MONTHLY.
  - Đọc game.leaderboard_entries theo score/rank.
  - Highlight hạng user hiện tại do backend so sánh session user_id.
*/

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = N'IX_leaderboards_scope_period_game'
      AND object_id = OBJECT_ID(N'game.leaderboards')
)
BEGIN
    CREATE INDEX IX_leaderboards_scope_period_game
    ON game.leaderboards(scope, period_start, period_end, game_id);
END
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = N'IX_leaderboard_entries_rank_score'
      AND object_id = OBJECT_ID(N'game.leaderboard_entries')
)
BEGIN
    CREATE INDEX IX_leaderboard_entries_rank_score
    ON game.leaderboard_entries(leaderboard_id, rank, score DESC, user_id);
END
GO

/*
  Dữ liệu demo an toàn: chỉ thêm khi bảng leaderboard_entries đang trống.
  Nếu project đã có dữ liệu thật từ game thì block này không chạy.
*/
IF NOT EXISTS (SELECT 1 FROM game.leaderboard_entries)
BEGIN
    DECLARE @today date = CAST(GETDATE() AS date);
    DECLARE @tomorrow date = DATEADD(day, 1, @today);
    DECLARE @weekStart date = DATEADD(day, 1 - DATEPART(weekday, @today), @today);
    DECLARE @weekEnd date = DATEADD(day, 7, @weekStart);
    DECLARE @monthStart date = DATEFROMPARTS(YEAR(@today), MONTH(@today), 1);
    DECLARE @monthEnd date = DATEADD(month, 1, @monthStart);

    DECLARE @gameId bigint;
    SELECT TOP 1 @gameId = id
    FROM game.games
    WHERE status = N'ACTIVE'
    ORDER BY id ASC;

    IF @gameId IS NOT NULL AND EXISTS (SELECT 1 FROM core.users)
    BEGIN
        DECLARE @dailyId bigint, @weeklyId bigint, @monthlyId bigint;

        SELECT TOP 1 @dailyId = id FROM game.leaderboards WHERE scope = N'DAILY' AND game_id = @gameId AND period_start = @today AND period_end = @tomorrow;
        IF @dailyId IS NULL
        BEGIN
            INSERT INTO game.leaderboards(scope, game_id, period_start, period_end)
            VALUES (N'DAILY', @gameId, @today, @tomorrow);
            SET @dailyId = SCOPE_IDENTITY();
        END

        SELECT TOP 1 @weeklyId = id FROM game.leaderboards WHERE scope = N'WEEKLY' AND game_id = @gameId AND period_start = @weekStart AND period_end = @weekEnd;
        IF @weeklyId IS NULL
        BEGIN
            INSERT INTO game.leaderboards(scope, game_id, period_start, period_end)
            VALUES (N'WEEKLY', @gameId, @weekStart, @weekEnd);
            SET @weeklyId = SCOPE_IDENTITY();
        END

        SELECT TOP 1 @monthlyId = id FROM game.leaderboards WHERE scope = N'MONTHLY' AND game_id = @gameId AND period_start = @monthStart AND period_end = @monthEnd;
        IF @monthlyId IS NULL
        BEGIN
            INSERT INTO game.leaderboards(scope, game_id, period_start, period_end)
            VALUES (N'MONTHLY', @gameId, @monthStart, @monthEnd);
            SET @monthlyId = SCOPE_IDENTITY();
        END

        ;WITH src AS (
            SELECT TOP 10
                   u.id AS user_id,
                   ROW_NUMBER() OVER (ORDER BY u.id ASC) AS rn
            FROM core.users u
            ORDER BY u.id ASC
        )
        INSERT INTO game.leaderboard_entries(leaderboard_id, user_id, score, rank)
        SELECT @dailyId, user_id, 120000 - rn * 7300, rn FROM src;

        ;WITH src AS (
            SELECT TOP 10
                   u.id AS user_id,
                   ROW_NUMBER() OVER (ORDER BY u.id ASC) AS rn
            FROM core.users u
            ORDER BY u.id ASC
        )
        INSERT INTO game.leaderboard_entries(leaderboard_id, user_id, score, rank)
        SELECT @weeklyId, user_id, 820000 - rn * 38100, rn FROM src;

        ;WITH src AS (
            SELECT TOP 10
                   u.id AS user_id,
                   ROW_NUMBER() OVER (ORDER BY u.id ASC) AS rn
            FROM core.users u
            ORDER BY u.id ASC
        )
        INSERT INTO game.leaderboard_entries(leaderboard_id, user_id, score, rank)
        SELECT @monthlyId, user_id, 4200000 - rn * 175000, rn FROM src;
    END
END
GO
