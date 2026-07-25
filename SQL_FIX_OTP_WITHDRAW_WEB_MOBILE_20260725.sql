USE [CasinoSimPlatform_Core];
GO

IF COL_LENGTH(N'core.otp_requests', N'purpose') IS NULL
BEGIN
    ALTER TABLE core.otp_requests ADD purpose NVARCHAR(30) NULL;
END
GO

UPDATE core.otp_requests
SET purpose = N'LEGACY'
WHERE purpose IS NULL;
GO

ALTER TABLE core.otp_requests ALTER COLUMN purpose NVARCHAR(30) NOT NULL;
GO

IF COL_LENGTH(N'core.otp_requests', N'attempt_count') IS NULL
BEGIN
    ALTER TABLE core.otp_requests
    ADD attempt_count INT NOT NULL
        CONSTRAINT DF_otp_requests_attempt_count DEFAULT (0);
END
GO

IF EXISTS (
    SELECT 1 FROM sys.check_constraints
    WHERE name = N'CK_otp_requests_purpose'
      AND parent_object_id = OBJECT_ID(N'core.otp_requests')
)
BEGIN
    ALTER TABLE core.otp_requests DROP CONSTRAINT CK_otp_requests_purpose;
END
GO

ALTER TABLE core.otp_requests
ADD CONSTRAINT CK_otp_requests_purpose
CHECK (purpose IN (N'WITHDRAW', N'PASSWORD', N'LEGACY'));
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = N'IX_otp_requests_user_purpose_created'
      AND object_id = OBJECT_ID(N'core.otp_requests')
)
BEGIN
    CREATE INDEX IX_otp_requests_user_purpose_created
    ON core.otp_requests(user_id, channel, purpose, created_at DESC)
    INCLUDE (expires_at, consumed_at, attempt_count);
END
GO
