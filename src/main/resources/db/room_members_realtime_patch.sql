USE CasinoSimPlatform_Core;
GO

/*
    Room presence cho admin xem user đang ở phòng nào.
    - Vào phòng: insert/update game.room_members
    - Đóng tab / rời game / đăng xuất: xóa record active
    - Nếu trình duyệt tắt ngang mất request leave: app sẽ dọn record có last_seen_at quá 120 giây
*/

IF OBJECT_ID(N'game.room_members', N'U') IS NULL
BEGIN
    CREATE TABLE game.room_members (
        id BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_room_members PRIMARY KEY,
        room_id BIGINT NOT NULL,
        user_id BIGINT NOT NULL,
        seat_no INT NULL,
        joined_at DATETIME2(3) NOT NULL CONSTRAINT DF_room_members_joined DEFAULT SYSUTCDATETIME(),
        left_at DATETIME2(3) NULL,
        last_seen_at DATETIME2(3) NOT NULL CONSTRAINT DF_room_members_last_seen DEFAULT SYSUTCDATETIME(),
        CONSTRAINT FK_room_members_room FOREIGN KEY (room_id) REFERENCES game.game_rooms(id),
        CONSTRAINT FK_room_members_user FOREIGN KEY (user_id) REFERENCES core.users(id)
    );
END
GO

IF COL_LENGTH('game.room_members', 'last_seen_at') IS NULL
BEGIN
    ALTER TABLE game.room_members ADD last_seen_at DATETIME2(3) NULL;
    EXEC(N'UPDATE game.room_members SET last_seen_at = COALESCE(left_at, joined_at, SYSUTCDATETIME()) WHERE last_seen_at IS NULL');
    ALTER TABLE game.room_members ALTER COLUMN last_seen_at DATETIME2(3) NOT NULL;
END
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.default_constraints dc
    JOIN sys.columns c ON c.default_object_id = dc.object_id
    WHERE dc.parent_object_id = OBJECT_ID(N'game.room_members')
      AND c.name = N'last_seen_at'
)
BEGIN
    ALTER TABLE game.room_members ADD CONSTRAINT DF_room_members_last_seen DEFAULT SYSUTCDATETIME() FOR last_seen_at;
END
GO

;WITH duplicated AS (
    SELECT id,
           ROW_NUMBER() OVER (PARTITION BY room_id, user_id ORDER BY last_seen_at DESC, id DESC) AS rn
    FROM game.room_members
    WHERE left_at IS NULL
)
DELETE FROM duplicated WHERE rn > 1;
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
    ON game.room_members(room_id, left_at, last_seen_at)
    INCLUDE (user_id, joined_at);
END
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = N'IX_room_members_active_user'
      AND object_id = OBJECT_ID(N'game.room_members')
)
BEGIN
    CREATE INDEX IX_room_members_active_user
    ON game.room_members(user_id, left_at, last_seen_at)
    INCLUDE (room_id, joined_at);
END
GO

/* Dọn dữ liệu test cũ nếu trước đó bị kẹt active quá lâu hoặc đã là record rời phòng */
DELETE FROM game.room_members
WHERE left_at IS NOT NULL
   OR (left_at IS NULL AND last_seen_at < DATEADD(SECOND, -120, SYSUTCDATETIME()));
GO
