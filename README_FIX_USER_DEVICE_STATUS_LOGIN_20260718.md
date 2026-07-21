# Fix đăng nhập: core.user_devices.status bị NULL

## Nguyên nhân
Hibernate luôn đưa cột `status` vào câu INSERT. Entity `UserDeviceEntity` trước đây không gán giá trị mặc định, vì vậy Hibernate gửi `NULL`. Default constraint của SQL Server không được áp dụng khi câu INSERT truyền NULL rõ ràng.

## Đã sửa
- `UserDeviceEntity.status` mặc định là `ACTIVE`.
- `@PrePersist` và `@PreUpdate` bảo đảm status không rỗng.
- `UserDeviceService.touchDevice()` gán `ACTIVE` cho thiết bị mới.
- `DeviceCenterRepository` luôn chèn status `ACTIVE` trong MERGE.
- Không thay đổi cơ chế khóa thiết bị: status `BLOCKED` vẫn được giữ nguyên.
- Không cần sửa CasinoApp.

## SQL
File `db/PATCH_FIX_USER_DEVICE_STATUS_LOGIN_20260718.sql` chỉ gia cố database hiện tại. Lỗi chính vẫn được sửa ở code Java.
