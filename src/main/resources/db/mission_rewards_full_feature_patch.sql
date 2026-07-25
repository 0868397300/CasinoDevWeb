USE [CasinoSimPlatform_Core];
GO

PRINT N'Patch: Nhiệm vụ nạp + cược, nhiệm vụ theo game và vòng quay may mắn';
GO

/* 1. Mở rộng chu kỳ nhiệm vụ */
IF EXISTS (
    SELECT 1 FROM sys.check_constraints
    WHERE name = N'CK_missions_period'
      AND parent_object_id = OBJECT_ID(N'promo.missions')
)
BEGIN
    ALTER TABLE [promo].[missions] DROP CONSTRAINT [CK_missions_period];
END
GO
ALTER TABLE [promo].[missions] WITH CHECK ADD CONSTRAINT [CK_missions_period]
CHECK ([period] IN (N'DAILY', N'WEEKLY', N'MONTHLY', N'ONCE'));
GO

/* 2. Mỗi người chơi có một tiến độ riêng cho từng chu kỳ */
IF EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = N'UX_mission_progress_unique'
      AND object_id = OBJECT_ID(N'promo.mission_progress')
)
BEGIN
    DROP INDEX [UX_mission_progress_unique] ON [promo].[mission_progress];
END
GO

IF COL_LENGTH(N'promo.mission_progress', N'period_key') IS NULL
    ALTER TABLE [promo].[mission_progress] ADD [period_key] nvarchar(32) NULL;
GO
IF COL_LENGTH(N'promo.mission_progress', N'reward_amount') IS NULL
    ALTER TABLE [promo].[mission_progress] ADD [reward_amount] bigint NULL;
GO
IF COL_LENGTH(N'promo.mission_progress', N'completed_at') IS NULL
    ALTER TABLE [promo].[mission_progress] ADD [completed_at] datetime2(3) NULL;
GO
IF COL_LENGTH(N'promo.mission_progress', N'claimed_at') IS NULL
    ALTER TABLE [promo].[mission_progress] ADD [claimed_at] datetime2(3) NULL;
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = N'UX_mission_progress_period'
      AND object_id = OBJECT_ID(N'promo.mission_progress')
)
BEGIN
    CREATE UNIQUE NONCLUSTERED INDEX [UX_mission_progress_period]
    ON [promo].[mission_progress]([mission_id], [user_id], [period_key])
    WHERE [period_key] IS NOT NULL;
END
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = N'IX_mission_progress_user_status'
      AND object_id = OBJECT_ID(N'promo.mission_progress')
)
BEGIN
    CREATE NONCLUSTERED INDEX [IX_mission_progress_user_status]
    ON [promo].[mission_progress]([user_id], [status], [updated_at] DESC)
    INCLUDE ([mission_id], [period_key], [reward_amount], [claimed_at]);
END
GO

/* 3. Index hỗ trợ tính tổng nạp theo chu kỳ */
IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = N'IX_deposit_orders_user_completed'
      AND object_id = OBJECT_ID(N'payment.deposit_orders')
)
BEGIN
    CREATE NONCLUSTERED INDEX [IX_deposit_orders_user_completed]
    ON [payment].[deposit_orders]([user_id], [completed_at] DESC)
    INCLUDE ([amount], [status]);
END
GO

/* 4. Dữ liệu mẫu cho ba loại nhiệm vụ thực tế */
DECLARE @MissionSeed TABLE(
    code nvarchar(50),
    name nvarchar(150),
    period nvarchar(10),
    target_json nvarchar(max),
    reward_chip bigint,
    is_active bit
);

INSERT INTO @MissionSeed(code, name, period, target_json, reward_chip, is_active)
VALUES
(
    N'DAILY_DEPOSIT_WAGER_100K',
    N'Nạp 100K và cược 300K',
    N'DAILY',
    N'{"type":"DEPOSIT_WAGER","depositTarget":100000,"wagerTarget":300000,"rewardType":"FIXED_CHIP","rewardChip":12000,"description":"Nạp thành công tối thiểu 100.000 VND và cược hợp lệ đủ 300.000 CHIP trong ngày."}',
    12000,
    1
),
(
    N'WEEKLY_FISH_DEPOSIT_WAGER',
    N'Chinh phục Bắn Cá tuần này',
    N'WEEKLY',
    N'{"type":"GAME_DEPOSIT_WAGER","gameCode":"FISH_01","depositTarget":200000,"wagerTarget":800000,"rewardType":"FIXED_CHIP","rewardChip":35000,"description":"Nạp tối thiểu 200.000 VND và cược hợp lệ đủ 800.000 CHIP trong game Bắn Cá trong tuần."}',
    35000,
    1
),
(
    N'DAILY_LUCKY_SPIN_DEPOSIT_WAGER',
    N'Nạp và cược nhận vòng quay may mắn',
    N'DAILY',
    N'{"type":"DEPOSIT_WAGER","depositTarget":100000,"wagerTarget":500000,"rewardType":"LUCKY_SPIN","rewardMinChip":5000,"rewardMaxChip":50000,"description":"Nạp tối thiểu 100.000 VND và cược đủ 500.000 CHIP để mở một vòng quay may mắn."}',
    5000,
    1
);

MERGE [promo].[missions] AS target
USING @MissionSeed AS src
ON target.code = src.code
WHEN MATCHED THEN UPDATE SET
    target.name = src.name,
    target.period = src.period,
    target.target_json = src.target_json,
    target.reward_chip = src.reward_chip,
    target.is_active = src.is_active
WHEN NOT MATCHED THEN
    INSERT(code, name, period, target_json, reward_chip, is_active)
    VALUES(src.code, src.name, src.period, src.target_json, src.reward_chip, src.is_active);
GO

PRINT N'Hoàn tất patch nhiệm vụ. Admin quản lý tại /admin/promotions/missions.';
GO
