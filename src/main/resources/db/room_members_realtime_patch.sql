USE CasinoSimPlatform_Core;
GO

IF OBJECT_ID(N'game.room_members', N'U') IS NULL
BEGIN
    CREATE TABLE game.room_members (
        id BIGINT IDENTITY(1,1) NOT NULL PRIMARY KEY,
        room_id BIGINT NOT NULL,
        user_id BIGINT NOT NULL,
        seat_no INT NULL,
        joined_at DATETIME2(7) NOT NULL CONSTRAINT DF_room_members_joined_at DEFAULT SYSUTCDATETIME(),
        left_at DATETIME2(7) NULL,
        CONSTRAINT FK_room_members_room FOREIGN KEY (room_id) REFERENCES game.game_rooms(id),
        CONSTRAINT FK_room_members_user FOREIGN KEY (user_id) REFERENCES core.users(id)
    );
END
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = N'UX_room_members_active_user_room'
      AND object_id = OBJECT_ID(N'game.room_members')
)
BEGIN
    CREATE UNIQUE INDEX UX_room_members_active_user_room
    ON game.room_members(room_id, user_id)
    WHERE left_at IS NULL;
END
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = N'IX_room_members_active_room'
      AND object_id = OBJECT_ID(N'game.room_members')
)
BEGIN
    CREATE INDEX IX_room_members_active_room
    ON game.room_members(room_id, left_at)
    INCLUDE (user_id, seat_no, joined_at);
END
GO

-- Dọn trạng thái treo khi test: chạy dòng dưới nếu server bị tắt ngang làm người chơi còn left_at NULL.
-- UPDATE game.room_members SET left_at = SYSUTCDATETIME() WHERE left_at IS NULL;
