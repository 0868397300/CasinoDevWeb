/* ============================================================
   PATCH: Fix Invalid object name 'game.jackpot_wins'
   Chạy script này 1 lần trong SQL Server trước khi test Đường Mạt Chượt.
   Tạo bảng jackpot_wins an toàn cho cả Core và History nếu DB hiện tại đang thiếu.
   ============================================================ */

IF DB_ID(N'CasinoSimPlatform_History') IS NOT NULL
BEGIN
    USE CasinoSimPlatform_History;

    IF SCHEMA_ID(N'game') IS NULL
        EXEC(N'CREATE SCHEMA game');

    IF OBJECT_ID(N'game.jackpot_wins', N'U') IS NULL
    BEGIN
        CREATE TABLE game.jackpot_wins (
            id         BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_jackpot_wins PRIMARY KEY,
            round_id   BIGINT NOT NULL,
            user_id    BIGINT NOT NULL,
            amount     BIGINT NOT NULL,
            created_at DATETIME2(3) NOT NULL CONSTRAINT DF_jackpot_wins_created DEFAULT SYSUTCDATETIME(),
            CONSTRAINT CK_jackpot_wins_amount CHECK (amount > 0)
        );
    END;

    IF NOT EXISTS (
        SELECT 1 FROM sys.indexes
        WHERE name = N'IX_jackpot_wins_user_time'
          AND object_id = OBJECT_ID(N'game.jackpot_wins')
    )
    BEGIN
        CREATE INDEX IX_jackpot_wins_user_time
        ON game.jackpot_wins(user_id, created_at DESC);
    END;

    IF NOT EXISTS (
        SELECT 1 FROM sys.indexes
        WHERE name = N'IX_jackpot_wins_created_desc'
          AND object_id = OBJECT_ID(N'game.jackpot_wins')
    )
    BEGIN
        CREATE INDEX IX_jackpot_wins_created_desc
        ON game.jackpot_wins(created_at DESC, id DESC)
        INCLUDE (round_id, user_id, amount);
    END;
END;
GO

IF DB_ID(N'CasinoSimPlatform_Core') IS NOT NULL
BEGIN
    USE CasinoSimPlatform_Core;

    IF SCHEMA_ID(N'game') IS NULL
        EXEC(N'CREATE SCHEMA game');

    IF OBJECT_ID(N'game.jackpot_wins', N'U') IS NULL
    BEGIN
        CREATE TABLE game.jackpot_wins (
            id         BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_core_jackpot_wins PRIMARY KEY,
            round_id   BIGINT NOT NULL,
            user_id    BIGINT NOT NULL,
            amount     BIGINT NOT NULL,
            created_at DATETIME2(3) NOT NULL CONSTRAINT DF_core_jackpot_wins_created DEFAULT SYSUTCDATETIME(),
            CONSTRAINT CK_core_jackpot_wins_amount CHECK (amount > 0)
        );
    END;

    IF NOT EXISTS (
        SELECT 1 FROM sys.indexes
        WHERE name = N'IX_core_jackpot_wins_user_time'
          AND object_id = OBJECT_ID(N'game.jackpot_wins')
    )
    BEGIN
        CREATE INDEX IX_core_jackpot_wins_user_time
        ON game.jackpot_wins(user_id, created_at DESC);
    END;

    IF NOT EXISTS (
        SELECT 1 FROM sys.indexes
        WHERE name = N'IX_core_jackpot_wins_created_desc'
          AND object_id = OBJECT_ID(N'game.jackpot_wins')
    )
    BEGIN
        CREATE INDEX IX_core_jackpot_wins_created_desc
        ON game.jackpot_wins(created_at DESC, id DESC)
        INCLUDE (round_id, user_id, amount);
    END;
END;
GO

PRINT N'Patch jackpot_wins completed.';
