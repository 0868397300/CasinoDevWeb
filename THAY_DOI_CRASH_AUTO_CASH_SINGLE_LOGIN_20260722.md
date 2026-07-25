# Thay đổi Crash: hiệu ứng, auto cashout và đăng nhập duy nhất

## Website và Spring Boot
- Nâng cấp thiên thạch: đuôi lửa nhiều lớp, mảnh vỡ, thiên thạch va chạm và hiệu ứng nổ.
- Auto cashout nhập từ 1.01x đến 1000.00x; ngưỡng được lưu trên vé cược.
- Spring Boot tự cashout tại ngưỡng đã chọn, không phụ thuộc tab/app hay độ trễ animation.
- Thêm `core.active_login_sessions` để mỗi tài khoản chỉ có một phiên WEB hoặc MOBILE hoạt động.
- Phiên đăng nhập sau bị từ chối; phiên đăng nhập trước vẫn giữ nguyên.

## Mobile Flutter
- Chặn khởi tạo game khi chưa đăng nhập.
- API trả 401/403 sẽ xóa token, thoát full-screen và chuyển về trang đăng nhập.
- Heartbeat xác thực phiên mỗi 45 giây.
- Thêm AUTO CASHOUT và ô nhập ngưỡng.
- Nâng cấp CustomPainter cho thiên thạch, đuôi lửa, mảnh vỡ, crater, va chạm và vụ nổ.

## Database
Chạy `SQL_UPDATE_CRASH_AUTO_CASHOUT_SINGLE_LOGIN_20260722.sql` nếu tài khoản SQL Server không có quyền để Spring Boot tự tạo bảng/cột.
