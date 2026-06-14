USE CasinoSimPlatform_Core;
GO

/* ============================================================
   Jackpot Wins History Patch
   Mục tiêu:
   - Tăng tốc trang /jackpot/winners và API /api/jackpots/wins.
   - Dữ liệu vẫn lấy thật từ game.jackpot_wins, không tạo lịch sử ảo.
   ============================================================ */

IF OBJECT_ID('game.jackpot_wins','U') IS NOT NULL
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM sys.indexes
        WHERE name = N'IX_jackpot_wins_created_desc'
          AND object_id = OBJECT_ID(N'game.jackpot_wins')
    )
    BEGIN
        CREATE INDEX IX_jackpot_wins_created_desc
        ON game.jackpot_wins(created_at DESC, id DESC)
        INCLUDE (user_id, round_id, amount);
    END
END
GO

IF OBJECT_ID('game.game_rounds','U') IS NOT NULL
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM sys.indexes
        WHERE name = N'IX_game_rounds_id_game_room'
          AND object_id = OBJECT_ID(N'game.game_rounds')
    )
    BEGIN
        CREATE INDEX IX_game_rounds_id_game_room
        ON game.game_rounds(id)
        INCLUDE (game_id, room_id, round_no, status);
    END
END
GO

/* View hỗ trợ kiểm tra nhanh trong SSMS.
   App vẫn query trực tiếp để có phân trang/search linh hoạt. */
CREATE OR ALTER VIEW game.v_jackpot_win_history
AS
SELECT
    jw.id,
    jw.user_id,
    COALESCE(u.username, N'Người chơi') AS username,
    jw.amount,
    jw.created_at,
    gr.id AS round_id,
    gr.round_no,
    g.id AS game_id,
    g.code AS game_code,
    COALESCE(g.name, N'Jackpot') AS game_name,
    r.id AS room_id,
    COALESCE(r.name, N'Jackpot pool') AS room_name
FROM game.jackpot_wins jw
LEFT JOIN core.users u ON u.id = jw.user_id
LEFT JOIN game.game_rounds gr ON gr.id = jw.round_id
LEFT JOIN game.games g ON g.id = gr.game_id
LEFT JOIN game.game_rooms r ON r.id = gr.room_id;
GO

/* Test nhanh sau khi chạy patch:
   SELECT TOP 20 * FROM game.v_jackpot_win_history ORDER BY created_at DESC, id DESC;
*/
