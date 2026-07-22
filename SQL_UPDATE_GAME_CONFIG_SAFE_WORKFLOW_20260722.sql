/* ============================================================
   SAFE GAME CONFIG WORKFLOW
   - Không tạo bảng mới.
   - Giữ lịch sử binding ngay trong game.game_rule_bindings.
   - Cấu hình mới chỉ ACTIVE tại biên tạo ván mới.
   - Snapshot luật/tỷ lệ được ghi vào History.game.game_rounds.
   ============================================================ */

USE CasinoSimPlatform_Core;
GO

/* Khóa lạc quan cho hai loại cấu hình. Không tạo bảng mới. */
IF COL_LENGTH('game.game_rule_sets', 'row_version') IS NULL
BEGIN
    ALTER TABLE game.game_rule_sets
        ADD row_version bigint NOT NULL
            CONSTRAINT DF_game_rule_sets_row_version DEFAULT 0;
END
GO

IF COL_LENGTH('game.odds_profiles', 'row_version') IS NULL
BEGIN
    ALTER TABLE game.odds_profiles
        ADD row_version bigint NOT NULL
            CONSTRAINT DF_odds_profiles_row_version DEFAULT 0;
END
GO

IF COL_LENGTH('game.game_rule_bindings', 'status') IS NULL
BEGIN
    ALTER TABLE game.game_rule_bindings
        ADD status nvarchar(20) NOT NULL
            CONSTRAINT DF_game_rule_bindings_status DEFAULT N'ACTIVE';
END
GO

IF COL_LENGTH('game.game_rule_bindings', 'apply_mode') IS NULL
BEGIN
    ALTER TABLE game.game_rule_bindings
        ADD apply_mode nvarchar(30) NOT NULL
            CONSTRAINT DF_game_rule_bindings_apply_mode DEFAULT N'NEXT_ROUND';
END
GO

IF COL_LENGTH('game.game_rule_bindings', 'effective_from') IS NULL
    ALTER TABLE game.game_rule_bindings ADD effective_from datetime2(3) NULL;
GO
IF COL_LENGTH('game.game_rule_bindings', 'activated_at') IS NULL
    ALTER TABLE game.game_rule_bindings ADD activated_at datetime2(3) NULL;
GO
IF COL_LENGTH('game.game_rule_bindings', 'superseded_at') IS NULL
    ALTER TABLE game.game_rule_bindings ADD superseded_at datetime2(3) NULL;
GO
IF COL_LENGTH('game.game_rule_bindings', 'cancelled_at') IS NULL
    ALTER TABLE game.game_rule_bindings ADD cancelled_at datetime2(3) NULL;
GO
IF COL_LENGTH('game.game_rule_bindings', 'reason') IS NULL
    ALTER TABLE game.game_rule_bindings ADD reason nvarchar(500) NULL;
GO
IF COL_LENGTH('game.game_rule_bindings', 'row_version') IS NULL
BEGIN
    ALTER TABLE game.game_rule_bindings
        ADD row_version bigint NOT NULL
            CONSTRAINT DF_game_rule_bindings_row_version DEFAULT 0;
END
GO

IF COL_LENGTH('game.game_rule_bindings', 'scope_room_key') IS NULL
BEGIN
    ALTER TABLE game.game_rule_bindings
        ADD scope_room_key AS (ISNULL(room_id, CONVERT(bigint,(-1)))) PERSISTED;
END
GO

/* Chuẩn hóa dữ liệu cũ trước khi thêm CHECK/UNIQUE index. */
UPDATE game.game_rule_bindings
SET status = CASE
        WHEN UPPER(LTRIM(RTRIM(ISNULL(status,N'')))) IN (N'SCHEDULED',N'ACTIVE',N'SUPERSEDED',N'CANCELLED')
            THEN UPPER(LTRIM(RTRIM(status)))
        ELSE N'ACTIVE'
    END,
    apply_mode = CASE
        WHEN UPPER(LTRIM(RTRIM(ISNULL(apply_mode,N'')))) = N'SCHEDULED_TIME'
            THEN N'SCHEDULED_TIME'
        ELSE N'NEXT_ROUND'
    END;
GO

UPDATE game.game_rule_bindings
SET activated_at = COALESCE(activated_at, created_at, SYSUTCDATETIME())
WHERE status = N'ACTIVE' AND activated_at IS NULL;
GO

/* Gắn gameCode cho bộ tỷ lệ cũ nếu bộ đó chỉ từng được dùng bởi đúng một game.
   Việc này giúp dữ liệu cũ tiếp tục xuất hiện đúng trong bước chọn tỷ lệ, không tạo bảng mới. */
;WITH profile_game AS (
    SELECT b.odds_profile_id,
           MIN(g.code) AS game_code,
           COUNT(DISTINCT b.game_id) AS game_count
    FROM game.game_rule_bindings b
    JOIN game.games g ON g.id = b.game_id
    WHERE b.odds_profile_id IS NOT NULL
    GROUP BY b.odds_profile_id
)
UPDATE op
SET op.params_json = JSON_MODIFY(
        JSON_MODIFY(
            CASE WHEN ISJSON(op.params_json)=1 THEN op.params_json ELSE N'{}' END,
            '$.gameCode', pg.game_code),
        '$.profileType',
        COALESCE(
            JSON_VALUE(CASE WHEN ISJSON(op.params_json)=1 THEN op.params_json ELSE N'{}' END, '$.profileType'),
            CONCAT(pg.game_code, N'_ODDS')))
FROM game.odds_profiles op
JOIN profile_game pg ON pg.odds_profile_id = op.id
WHERE pg.game_count = 1
  AND NULLIF(LTRIM(RTRIM(JSON_VALUE(
        CASE WHEN ISJSON(op.params_json)=1 THEN op.params_json ELSE N'{}' END,
        '$.gameCode'))), N'') IS NULL;
GO

/* DB cũ có thể đã có nhiều binding cùng phạm vi. Giữ bản mới nhất ACTIVE,
   chuyển bản cũ thành lịch sử để không còn hai cấu hình chạy đồng thời. */
;WITH ranked AS (
    SELECT id,
           ROW_NUMBER() OVER (
               PARTITION BY game_id, ISNULL(room_id, -1)
               ORDER BY id DESC
           ) AS rn
    FROM game.game_rule_bindings
    WHERE status = N'ACTIVE'
)
UPDATE b
SET b.status = N'SUPERSEDED',
    b.superseded_at = COALESCE(b.superseded_at, SYSUTCDATETIME()),
    b.row_version = b.row_version + 1
FROM game.game_rule_bindings b
JOIN ranked r ON r.id = b.id
WHERE r.rn > 1;
GO

/* Nếu bản cũ từng có nhiều lịch chờ cùng phạm vi, giữ lịch mới nhất và hủy phần còn lại. */
;WITH ranked_scheduled AS (
    SELECT id,
           ROW_NUMBER() OVER (
               PARTITION BY game_id, ISNULL(room_id, -1)
               ORDER BY id DESC
           ) AS rn
    FROM game.game_rule_bindings
    WHERE status = N'SCHEDULED'
)
UPDATE b
SET b.status = N'CANCELLED',
    b.cancelled_at = COALESCE(b.cancelled_at, SYSUTCDATETIME()),
    b.reason = CONCAT(ISNULL(b.reason,N''), N' | Tự hủy do trùng lịch khi nâng cấp workflow'),
    b.row_version = b.row_version + 1
FROM game.game_rule_bindings b
JOIN ranked_scheduled r ON r.id = b.id
WHERE r.rn > 1;
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.check_constraints
    WHERE name = N'CK_game_rule_bindings_status'
      AND parent_object_id = OBJECT_ID(N'game.game_rule_bindings')
)
BEGIN
    ALTER TABLE game.game_rule_bindings WITH CHECK
        ADD CONSTRAINT CK_game_rule_bindings_status
        CHECK (status IN (N'SCHEDULED', N'ACTIVE', N'SUPERSEDED', N'CANCELLED'));
END
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.check_constraints
    WHERE name = N'CK_game_rule_bindings_apply_mode'
      AND parent_object_id = OBJECT_ID(N'game.game_rule_bindings')
)
BEGIN
    ALTER TABLE game.game_rule_bindings WITH CHECK
        ADD CONSTRAINT CK_game_rule_bindings_apply_mode
        CHECK (apply_mode IN (N'NEXT_ROUND', N'SCHEDULED_TIME'));
END
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = N'UX_game_rule_bindings_one_active_scope'
      AND object_id = OBJECT_ID(N'game.game_rule_bindings')
)
BEGIN
    CREATE UNIQUE INDEX UX_game_rule_bindings_one_active_scope
        ON game.game_rule_bindings(game_id, scope_room_key)
        WHERE status = N'ACTIVE';
END
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = N'UX_game_rule_bindings_one_scheduled_scope'
      AND object_id = OBJECT_ID(N'game.game_rule_bindings')
)
BEGIN
    CREATE UNIQUE INDEX UX_game_rule_bindings_one_scheduled_scope
        ON game.game_rule_bindings(game_id, scope_room_key)
        WHERE status = N'SCHEDULED';
END
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = N'IX_game_rule_bindings_safe_resolve'
      AND object_id = OBJECT_ID(N'game.game_rule_bindings')
)
BEGIN
    CREATE INDEX IX_game_rule_bindings_safe_resolve
        ON game.game_rule_bindings(game_id, room_id, status, effective_from, id)
        INCLUDE(ruleset_id, odds_profile_id, activated_at);
END
GO

USE CasinoSimPlatform_History;
GO

IF COL_LENGTH('game.game_rounds', 'binding_id') IS NULL
    ALTER TABLE game.game_rounds ADD binding_id bigint NULL;
GO
IF COL_LENGTH('game.game_rounds', 'ruleset_id') IS NULL
    ALTER TABLE game.game_rounds ADD ruleset_id bigint NULL;
GO
IF COL_LENGTH('game.game_rounds', 'odds_profile_id') IS NULL
    ALTER TABLE game.game_rounds ADD odds_profile_id bigint NULL;
GO
IF COL_LENGTH('game.game_rounds', 'rule_snapshot_json') IS NULL
    ALTER TABLE game.game_rounds ADD rule_snapshot_json nvarchar(max) NULL;
GO
IF COL_LENGTH('game.game_rounds', 'odds_snapshot_json') IS NULL
    ALTER TABLE game.game_rounds ADD odds_snapshot_json nvarchar(max) NULL;
GO
IF COL_LENGTH('game.game_rounds', 'config_applied_at') IS NULL
    ALTER TABLE game.game_rounds ADD config_applied_at datetime2(3) NULL;
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.check_constraints
    WHERE name = N'CK_game_rounds_rule_snapshot_json'
      AND parent_object_id = OBJECT_ID(N'game.game_rounds')
)
BEGIN
    ALTER TABLE game.game_rounds WITH CHECK
        ADD CONSTRAINT CK_game_rounds_rule_snapshot_json
        CHECK (rule_snapshot_json IS NULL OR ISJSON(rule_snapshot_json)=1);
END
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.check_constraints
    WHERE name = N'CK_game_rounds_odds_snapshot_json'
      AND parent_object_id = OBJECT_ID(N'game.game_rounds')
)
BEGIN
    ALTER TABLE game.game_rounds WITH CHECK
        ADD CONSTRAINT CK_game_rounds_odds_snapshot_json
        CHECK (odds_snapshot_json IS NULL OR ISJSON(odds_snapshot_json)=1);
END
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = N'IX_game_rounds_config_snapshot'
      AND object_id = OBJECT_ID(N'game.game_rounds')
)
BEGIN
    CREATE INDEX IX_game_rounds_config_snapshot
        ON game.game_rounds(binding_id, ruleset_id, odds_profile_id);
END
GO

PRINT N'Đã cập nhật workflow cấu hình game an toàn.';
GO
