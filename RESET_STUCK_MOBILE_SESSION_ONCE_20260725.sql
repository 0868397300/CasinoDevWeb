USE CasinoSimPlatform_Core;
GO

-- Chạy MỘT LẦN trước khi test V6 để xóa phiên bị kẹt do các bản cũ.
-- Đổi username bên dưới thành tài khoản cần giải phóng.
DECLARE @username NVARCHAR(100) = N'okzal2509';
DECLARE @userId BIGINT = (
    SELECT TOP 1 id
    FROM core.users
    WHERE username = @username
);

IF @userId IS NULL
BEGIN
    THROW 50001, N'Không tìm thấy username cần giải phóng.', 1;
END;

UPDATE core.refresh_tokens
SET revoked_at = COALESCE(revoked_at, SYSUTCDATETIME())
WHERE user_id = @userId
  AND revoked_at IS NULL;

DELETE FROM core.active_login_sessions
WHERE user_id = @userId;

SELECT
    @username AS username,
    @userId AS user_id,
    (SELECT COUNT(*) FROM core.active_login_sessions WHERE user_id = @userId) AS active_session_count,
    (SELECT COUNT(*) FROM core.refresh_tokens WHERE user_id = @userId AND revoked_at IS NULL) AS active_refresh_token_count;
GO
