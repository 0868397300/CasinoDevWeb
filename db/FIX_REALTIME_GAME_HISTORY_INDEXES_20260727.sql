USE [CasinoSimPlatform_History];
GO

/*
  Tối ưu truy vấn lịch sử realtime của Baccarat và Tài Xỉu.
  Có thể chạy lại an toàn.
*/

IF OBJECT_ID(N'game.game_rounds', N'U') IS NOT NULL
AND NOT EXISTS (
    SELECT 1
    FROM sys.indexes
    WHERE object_id = OBJECT_ID(N'game.game_rounds')
      AND name = N'IX_game_rounds_room_status_round_no'
)
BEGIN
    CREATE INDEX IX_game_rounds_room_status_round_no
        ON game.game_rounds(room_id, status, round_no DESC)
        INCLUDE (outcome_json, settled_at);
END;
GO

IF OBJECT_ID(N'game.game_rounds', N'U') IS NOT NULL
AND NOT EXISTS (
    SELECT 1
    FROM sys.indexes
    WHERE object_id = OBJECT_ID(N'game.game_rounds')
      AND name = N'IX_game_rounds_game_status_settled'
)
BEGIN
    CREATE INDEX IX_game_rounds_game_status_settled
        ON game.game_rounds(game_id, status, settled_at DESC, id DESC)
        INCLUDE (round_no, outcome_json);
END;
GO
