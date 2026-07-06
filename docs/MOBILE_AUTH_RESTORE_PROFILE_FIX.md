# Mobile Auth - bản hoàn thiện khôi phục hồ sơ

Bản backend này giữ các API auth mobile đã có:

- `POST /api/mobile/auth/register`
- `POST /api/mobile/auth/login`
- `POST /api/mobile/auth/refresh`
- `POST /api/mobile/auth/logout`
- `GET /api/mobile/auth/me`

## Sửa lỗi fingerprint

Đã sửa `MobileAuthService.normalizeFingerprint(...)` để không còn lỗi:

```text
StringIndexOutOfBoundsException: Range [0, 64) out of bounds for length 43
```

Nguyên nhân là hàm `sha256()` trả về Base64 URL-safe dài khoảng 43 ký tự, nhưng code cũ lại cắt `substring(0, 64)` cố định.

Bản mới chỉ cắt nếu chuỗi dài hơn 128 ký tự để phù hợp `core.user_devices.device_fingerprint`.

## Flutter dùng `/me`

Flutter sẽ gọi `GET /api/mobile/auth/me` khi mở lại app để tải hồ sơ người dùng từ token đã lưu trong secure storage.
