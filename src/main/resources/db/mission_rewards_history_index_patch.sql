USE [CasinoSimPlatform_History];
GO
PRINT N'Patch index hỗ trợ tính tiến độ nhiệm vụ từ lịch sử cược';
GO
IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = N'IX_bets_user_placed_mission'
      AND object_id = OBJECT_ID(N'game.bets')
)
BEGIN
    CREATE NONCLUSTERED INDEX [IX_bets_user_placed_mission]
    ON [game].[bets]([user_id], [placed_at] DESC)
    INCLUDE ([round_id], [total_stake], [status]);
END
GO
PRINT N'Hoàn tất index nhiệm vụ trong History DB.';
GO
