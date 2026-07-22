/*
  Crash Auto Cashout + chặn đăng nhập trùng Website/Mobile
  Script idempotent: có thể chạy lại nhiều lần.
  Project cũng tự kiểm tra/tạo các cấu trúc này khi Spring Boot khởi động.
*/

USE [CasinoSimPlatform_Core];
GO

IF OBJECT_ID(N'core.active_login_sessions', N'U') IS NULL
BEGIN
    CREATE TABLE core.active_login_sessions (
        user_id BIGINT NOT NULL,
        session_key NVARCHAR(128) NOT NULL,
        channel NVARCHAR(10) NOT NULL,
        device_id UNIQUEIDENTIFIER NULL,
        created_at DATETIME2(3) NOT NULL
            CONSTRAINT DF_active_login_sessions_created_at DEFAULT SYSUTCDATETIME(),
        last_seen_at DATETIME2(3) NOT NULL
            CONSTRAINT DF_active_login_sessions_last_seen_at DEFAULT SYSUTCDATETIME(),
        expires_at DATETIME2(3) NOT NULL,
        CONSTRAINT PK_active_login_sessions PRIMARY KEY (user_id),
        CONSTRAINT UQ_active_login_sessions_session_key UNIQUE (session_key),
        CONSTRAINT CK_active_login_sessions_channel CHECK (channel IN (N'WEB', N'MOBILE')),
        CONSTRAINT FK_active_login_sessions_user
            FOREIGN KEY (user_id) REFERENCES core.users(id) ON DELETE CASCADE
    );

    CREATE INDEX IX_active_login_sessions_expires_at
        ON core.active_login_sessions(expires_at);
END;
GO

USE [CasinoSimPlatform_History];
GO

IF COL_LENGTH(N'game.bets', N'auto_cashout_multiplier') IS NULL
BEGIN
    ALTER TABLE game.bets
        ADD auto_cashout_multiplier DECIMAL(18,4) NULL;
END;
GO

IF NOT EXISTS (
    SELECT 1
    FROM sys.indexes
    WHERE name = N'UQ_crash_cashouts_bet_id'
      AND object_id = OBJECT_ID(N'game.crash_cashouts')
)
AND NOT EXISTS (
    SELECT bet_id
    FROM game.crash_cashouts
    GROUP BY bet_id
    HAVING COUNT(1) > 1
)
BEGIN
    CREATE UNIQUE INDEX UQ_crash_cashouts_bet_id
        ON game.crash_cashouts(bet_id);
END;
GO
