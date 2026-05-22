# OTP Email thật

Tính năng OTP đã được sửa để gửi email thật bằng Jakarta Mail trực tiếp, không dùng `spring-boot-starter-mail`.

## File chính đã sửa

- `pom.xml`
- `src/main/java/sopvn/demo/core/service/OtpDeliveryService.java`
- `src/main/resources/application.properties`
- `src/main/resources/application-local.properties`
- `src/main/resources/templates/client/pages/me-center.html`

## Cấu hình để gửi Gmail thật

Mở `src/main/resources/application-local.properties`, sửa các dòng sau:

```properties
app.otp.email.enabled=true
app.otp.from=yourgmail@gmail.com
app.otp.smtp.host=smtp.gmail.com
app.otp.smtp.port=587
app.otp.smtp.username=yourgmail@gmail.com
app.otp.smtp.password=YOUR_GMAIL_APP_PASSWORD
app.otp.smtp.auth=true
app.otp.smtp.starttls=true
```

Lưu ý: Gmail bắt buộc dùng **App Password**, không dùng mật khẩu đăng nhập Gmail thường.

## Test

- Đổi mật khẩu: `/me/password` -> Gửi OTP đổi mật khẩu.
- Rút tiền lớn: `/me/withdraw` -> nhập từ 5000 CHIP -> Gửi OTP rút tiền lớn.

Nếu chưa bật `app.otp.email.enabled=true` hoặc chưa điền SMTP username/password, hệ thống sẽ báo lỗi cấu hình thay vì gửi OTP giả.
