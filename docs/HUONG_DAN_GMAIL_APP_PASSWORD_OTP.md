# Hướng dẫn cấu hình Gmail App Password để gửi OTP

## Vì sao xuất hiện lỗi SMTP 535?

Thông báo `535 Username and Password not accepted` nghĩa là Gmail không chấp nhận thông tin xác thực SMTP. Với project này, không dùng mật khẩu đăng nhập Gmail thông thường. Hãy dùng **Gmail App Password**.

## Bước 1 — Bật Xác minh 2 bước

1. Đăng nhập tài khoản Google dùng để gửi OTP.
2. Mở **Quản lý Tài khoản Google**.
3. Chọn **Bảo mật**.
4. Trong phần **Cách bạn đăng nhập vào Google**, mở **Xác minh 2 bước**.
5. Hoàn tất cấu hình bằng số điện thoại, Google Prompt hoặc phương thức được Google cung cấp.

## Bước 2 — Tạo App Password

1. Sau khi đã bật Xác minh 2 bước, quay lại trang **Bảo mật**.
2. Tìm **Mật khẩu ứng dụng / App passwords**. Có thể dùng ô tìm kiếm của trang tài khoản Google.
3. Xác minh lại mật khẩu tài khoản nếu Google yêu cầu.
4. Tạo tên ứng dụng, ví dụ: `CasinoWeb SMTP`.
5. Bấm **Tạo / Create**.
6. Sao chép mật khẩu 16 ký tự Google vừa cấp. Google chỉ hiển thị đầy đủ mật khẩu này một lần.

> Không dùng mật khẩu Gmail thường. Không commit App Password lên GitHub. Nếu App Password từng bị đưa lên Git, hãy thu hồi nó và tạo mật khẩu mới.

## Bước 3 — Cấu hình bằng PowerShell

Mở PowerShell tại project và chạy trong **cùng cửa sổ terminal sẽ khởi động Spring Boot**:

```powershell
$env:OTP_EMAIL_ENABLED="true"
$env:OTP_CONSOLE_FALLBACK="false"
$env:OTP_SMTP_USERNAME="email-cua-ban@gmail.com"
$env:OTP_SMTP_PASSWORD="mat-khau-ung-dung-16-ky-tu"
$env:OTP_FROM_EMAIL="email-cua-ban@gmail.com"

.\mvnw.cmd clean spring-boot:run
```

Project tự bỏ khoảng trắng trong App Password. Tuy vậy, nên dán liền 16 ký tự để dễ kiểm tra.

## Bước 4 — Cấu hình trong Spring Tool Suite

1. Chọn **Run → Run Configurations…**.
2. Chọn cấu hình **Spring Boot App** của `CasinoWeb`.
3. Mở tab **Environment**.
4. Thêm các biến:

| Name | Value |
|---|---|
| `OTP_EMAIL_ENABLED` | `true` |
| `OTP_CONSOLE_FALLBACK` | `false` |
| `OTP_SMTP_USERNAME` | Gmail đầy đủ |
| `OTP_SMTP_PASSWORD` | App Password 16 ký tự |
| `OTP_FROM_EMAIL` | Cùng Gmail gửi OTP |

5. Bấm **Apply → Run**.

## Chế độ test local không cần Gmail

```powershell
$env:OTP_EMAIL_ENABLED="false"
$env:OTP_CONSOLE_FALLBACK="true"
.\mvnw.cmd spring-boot:run
```

OTP sẽ được in trong console Spring Boot. Chỉ dùng chế độ này để test local.

## Checklist xử lý lỗi

- Username phải là địa chỉ Gmail đầy đủ, ví dụ `abc@gmail.com`.
- Đã bật Xác minh 2 bước.
- Dùng App Password, không dùng mật khẩu Gmail thường.
- App Password chưa bị thu hồi.
- Chạy Spring Boot trong đúng terminal/cấu hình STS có biến môi trường.
- Không có khoảng trắng hoặc ký tự xuống dòng do copy sai.
- Nếu vừa đổi mật khẩu tài khoản Google, hãy tạo App Password mới.
