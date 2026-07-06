# Mobile Auth API - core.users / refresh_tokens / user_devices / security_events

## Endpoint

```text
POST /api/mobile/auth/register
POST /api/mobile/auth/login
POST /api/mobile/auth/refresh
POST /api/mobile/auth/logout
GET  /api/mobile/auth/me
```

## Bảng sử dụng

- `core.users`: username, email, phone, status.
- `core.user_credentials`: password_hash.
- `core.refresh_tokens`: token_hash, expires_at, revoked_at, device_id.
- `core.user_devices`: device_fingerprint, platform, last_seen_at.
- `core.security_events`: type, ip, user_agent, created_at.

## Header từ Flutter

```text
Authorization: Bearer <access_token>
X-Device-Fingerprint: <fingerprint ổn định trên thiết bị>
X-Device-Platform: ANDROID/IOS/WEB
X-App-Client: flutter-mobile
```

## Kiểm thử nhanh

```powershell
curl http://localhost:8080/api/mobile/health
```

Đăng nhập:

```powershell
curl -X POST http://localhost:8080/api/mobile/auth/login `
  -H "Content-Type: application/json" `
  -H "X-Device-Fingerprint: test-device" `
  -H "X-Device-Platform: ANDROID" `
  -d "{\"loginKey\":\"demo\",\"password\":\"123456\"}"
```

Kiểm tra dữ liệu:

```sql
SELECT TOP 20 * FROM core.refresh_tokens ORDER BY created_at DESC;
SELECT TOP 20 * FROM core.user_devices ORDER BY last_seen_at DESC;
SELECT TOP 20 * FROM core.security_events ORDER BY created_at DESC;
```
