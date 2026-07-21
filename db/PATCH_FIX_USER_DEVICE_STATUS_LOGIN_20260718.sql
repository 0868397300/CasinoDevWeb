USE CasinoSimPlatform_Core;
GO

/*
    Gia cố core.user_devices.status.
    Lưu ý: lỗi đăng nhập chính phát sinh do Hibernate truyền NULL trực tiếp.
    Cần dùng đồng thời CasinoWeb đã sửa.
*/

IF OBJECT_ID(N'core.user_devices', N'U') IS NULL
BEGIN
    THROW 50001, N'Không tìm thấy bảng core.user_devices.', 1;
END
GO

IF COL_LENGTH(N'core.user_devices', N'status') IS NULL
BEGIN
    ALTER TABLE core.user_devices
    ADD status NVARCHAR(20) NULL;
END
GO

UPDATE core.user_devices
SET status = N'ACTIVE'
WHERE status IS NULL OR LTRIM(RTRIM(status)) = N'';
GO

ALTER TABLE core.user_devices
ALTER COLUMN status NVARCHAR(20) NOT NULL;
GO

IF NOT EXISTS (
    SELECT 1
    FROM sys.default_constraints dc
    INNER JOIN sys.columns c
        ON c.object_id = dc.parent_object_id
       AND c.column_id = dc.parent_column_id
    WHERE dc.parent_object_id = OBJECT_ID(N'core.user_devices')
      AND c.name = N'status'
)
BEGIN
    ALTER TABLE core.user_devices
    ADD CONSTRAINT DF_user_devices_status
        DEFAULT (N'ACTIVE') FOR status;
END
GO

IF OBJECT_ID(N'core.CK_user_devices_status', N'C') IS NULL
   AND OBJECT_ID(N'CK_user_devices_status', N'C') IS NULL
BEGIN
    ALTER TABLE core.user_devices WITH CHECK
    ADD CONSTRAINT CK_user_devices_status
        CHECK (status IN (N'ACTIVE', N'BLOCKED'));

    ALTER TABLE core.user_devices
    CHECK CONSTRAINT CK_user_devices_status;
END
GO

SELECT
    status,
    COUNT_BIG(*) AS device_count
FROM core.user_devices
GROUP BY status
ORDER BY status;
GO

PRINT N'Hoàn tất gia cố core.user_devices.status.';
GO
