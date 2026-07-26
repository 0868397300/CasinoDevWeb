# Checklist test bản sửa 2026-07-27

## 0. Chuẩn bị

Website:

```powershell
cd C:\developer\sts-workspaces\CasinoWeb
.\mvnw.cmd clean
.\mvnw.cmd spring-boot:run
```

Xóa cache cứng trình duyệt bằng `Ctrl + F5` để nhận CSS/JS mới.

Nếu tab Hoàn tiền báo chưa có chương trình, chạy một lần:

```text
db/ENSURE_CASHBACK_WEEKLY_20260727.sql
```

Script này tạo chương trình `CASHBACK_WEEKLY` riêng; không sửa khuyến mãi nạp cuối tuần.

## 1. Đường Mạt Chượt fullscreen

1. Từ trang chi tiết game, bấm **Chơi ngay**.
2. Kiểm tra game ở 1920×1080.
3. Kiểm tra ở 1366×768.
4. Thu nhỏ chiều cao trình duyệt.
5. Thử quay thường, auto, mua Scatter, mở Luật chơi và Bảng trả thưởng.

Kết quả đúng:

- Game chiếm trọn một viewport.
- Trang không có thanh cuộn dọc.
- Bàn 5×5 luôn hiển thị đầy đủ.
- Bên phải có multiplier, kết quả, cược, auto và nút quay.
- Chỉ vùng chi tiết kết quả được phép cuộn nội bộ khi nội dung dài.
- Modal luật/bảng trả thưởng vẫn mở và đóng bình thường.

## 2. Không logout khi mở/chuyển/đóng tab game

1. Đăng nhập ở tab Trang chủ.
2. Mở Đường Mạt Chượt hoặc game khác trong tab mới.
3. Chuyển qua lại giữa hai tab ít nhất 30 giây.
4. Chơi một ván.
5. Đóng tab game.
6. Quay lại tab Trang chủ, chờ thêm 20 giây rồi mở Ví hoặc Trung tâm của tôi.

Kết quả đúng:

- Tab Trang chủ không bị chuyển về đăng nhập.
- Việc trình duyệt freeze tab nền không được coi là đóng web.
- Đóng/reload tab game không gửi tín hiệu đóng phiên dùng chung.
- Cả hai tab vẫn duy trì heartbeat khi đang mở.
- Nút **Thoát** vẫn đăng xuất bình thường.

## 3. OTP Gmail

1. Làm theo `docs/HUONG_DAN_GMAIL_APP_PASSWORD_OTP.md`.
2. Khởi động lại Spring Boot sau khi đặt biến môi trường.
3. Vào **Rút tiền**, bấm gửi OTP.
4. Kiểm tra hộp thư đến và Spam.
5. Nhập OTP đúng.

Kết quả đúng:

- Không còn thông báo “Chưa cấu hình SMTP”.
- Không còn lỗi Gmail 535.
- Email nhận OTP trong thời gian hợp lý.
- OTP đúng xác minh được lệnh rút.

## 4. Tab Hoàn tiền trong Nhận thưởng

1. Vào **Trung tâm của tôi → Nhận thưởng**.
2. Chọn tab **Hoàn tiền**.
3. Kiểm tra kỳ đối soát, tỷ lệ, tổng cược, payout, thua ròng và tiền hoàn.
4. Với game đủ điều kiện, bấm nhận tiền hoàn.
5. Reload trang và thử bấm lại.

Kết quả đúng:

- Tab Hoàn tiền nằm cùng Nhiệm vụ, Thưởng BXH và Khuyến mãi.
- Tiền hoàn tính theo `max(0, tổng cược - tổng payout)` của từng game.
- Khuyến mãi nạp `WEEKEND_DEPOSIT` không bị nhận nhầm thành cashback.
- Một game trong cùng kỳ không nhận trùng.
- Sau khi nhận, ví có ledger loại `CASHBACK`.
- Hiển thị tiến độ doanh số mở khóa trước khi rút.

SQL kiểm tra:

```sql
USE CasinoSimPlatform_Core;

SELECT p.code, p.name, p.is_active, r.rule_type, r.params_json
FROM promo.promotions p
LEFT JOIN promo.promotion_rules r ON r.promotion_id = p.id
WHERE p.code = N'CASHBACK_WEEKLY';

SELECT TOP 20 id, user_id, promotion_id, ref_type, ref_id,
       granted_chip, required_wager, current_wager, wagering_status, claim_at
FROM promo.promotion_claims
WHERE ref_type = N'CASHBACK_GAME'
ORDER BY id DESC;

SELECT TOP 20 id, wallet_id, type, amount, ref_type, ref_id, created_at
FROM wallet.wallet_ledger_entries
WHERE type = N'CASHBACK'
ORDER BY id DESC;
```

## 5. Trung tâm cấu hình game Admin

1. Đăng nhập Admin.
2. Mở **Game Management → Trung tâm cấu hình game**.
3. Chuyển lần lượt: Tổng quan → Luật vận hành → Tỷ lệ trả thưởng → Triển khai.

Kết quả đúng:

- Phần đầu Tổng quan dùng cùng khung tối, tab và khoảng cách với ba trang còn lại.
- Tiêu đề trắng nằm trên nền tối, không còn trắng trên nền sáng.
- Tab active và các nút dễ đọc.
- Các card/bảng nền sáng vẫn dùng chữ tối.

## 6. Kiểm tra console

Không được còn:

- tự chuyển `/auth/login` khi chỉ chuyển tab hoặc đóng tab game;
- lỗi JavaScript trong `ephemeral-web-session.js`;
- trang Đường Mạt Chượt cuộn dọc;
- thông báo SMTP chưa cấu hình sau khi đã đặt đủ biến;
- `WEEKEND_DEPOSIT` xuất hiện trong tab Hoàn tiền;
- chữ trắng trên nền sáng ở dashboard Game Config Center.
