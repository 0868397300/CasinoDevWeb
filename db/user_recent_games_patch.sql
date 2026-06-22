USE CasinoSimPlatform_Core;
GO

IF OBJECT_ID(N'game.user_recent_games', N'U') IS NULL
BEGIN
    CREATE TABLE game.user_recent_games (
        user_id BIGINT NOT NULL,
        game_id BIGINT NOT NULL,
        last_played_at DATETIME2(3) NOT NULL CONSTRAINT DF_user_recent_games_last_played_at DEFAULT SYSUTCDATETIME(),
        CONSTRAINT PK_user_recent_games PRIMARY KEY (user_id, game_id),
        CONSTRAINT FK_user_recent_games_user FOREIGN KEY (user_id) REFERENCES core.users(id) ON DELETE CASCADE,
        CONSTRAINT FK_user_recent_games_game FOREIGN KEY (game_id) REFERENCES game.games(id) ON DELETE CASCADE
    );
END
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE object_id = OBJECT_ID(N'game.user_recent_games') AND name = N'IX_user_recent_games_user_last_played')
BEGIN
    CREATE INDEX IX_user_recent_games_user_last_played
        ON game.user_recent_games(user_id, last_played_at DESC)
        INCLUDE(game_id);
END
GO
