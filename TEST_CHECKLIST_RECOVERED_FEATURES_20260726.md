# THỨ TỰ TEST CÁC TÍNH NĂNG ĐÃ KHÔI PHỤC

## 0. Chuẩn bị

### Chạy SQL một lần
Chạy file `CasinoWeb/db/FIX_RECOVERED_FEATURES_20260726.sql` trong SSMS.

### Cấu hình OTP Gmail
Gmail 535 là lỗi thông tin SMTP, không thể sửa bằng code khi dùng sai mật khẩu. Phải dùng Gmail App Password:

```powershell
$env:OTP_EMAIL_ENABLED="true"
$env:OTP_CONSOLE_FALLBACK="false"
$env:OTP_SMTP_USERNAME="email-cua-ban@gmail.com"
$env:OTP_SMTP_PASSWORD="app-password-16-ky-tu"
$env:OTP_FROM_EMAIL="email-cua-ban@gmail.com"
```

Không dùng mật khẩu Gmail thường. App Password từng đưa lên Git phải thu hồi và tạo mới.

Test local không cần Gmail:

```powershell
$env:OTP_EMAIL_ENABLED="false"
$env:OTP_CONSOLE_FALLBACK="true"
```

### Chạy sạch

```powershell
cd C:\developer\sts-workspaces\CasinoWeb
mvnw.cmd clean
mvnw.cmd spring-boot:run
```

```powershell
cd D:\Casino\CasinoApp
flutter clean
flutter pub get
adb reverse tcp:8080 tcp:8080
flutter run --dart-define-from-file=env/dev-phone-hoang.json
```

## 1. Mobile Tài Xỉu
- Mở game và chơi ít nhất ba ván.
- Góc trên bên phải không còn dãy lịch sử/chấm kết quả.
- Nút **Lịch sử** vẫn mở popup và dữ liệu trong popup vẫn đúng.
- Cược, popup thắng thua và cộng/trừ CHIP không đổi.

## 2. Baccarat
- Ghi số dư trước cược.
- Đặt cược: số dư giảm đúng tổng cược.
- Chờ settle: số dư cập nhật đúng thắng/thua.
- Nếu realtime chậm, số dư đồng bộ lại trong tối đa khoảng 4 giây.
- Refresh trang vẫn đúng số dư backend.

## 3. Đường Mạt Chượt
Test ở 1920×1080, 1366×768, cửa sổ thu nhỏ và DevTools mobile landscape.
- Bàn 5×5 luôn vuông, nằm trong viewport.
- Không tràn ngang/dọc.
- Nút cược/quay và số dư vẫn nhìn thấy.

## 4. Quyết Chiến
Test quay thường và auto.

Công thức mỗi lượt:

`Số dư sau = Số dư trước - tiền cược + payout`

- Ván thua phải giảm đúng tiền cược.
- Ván thắng vẫn trừ cược trước rồi mới cộng thưởng.
- Mỗi lượt dùng request ID riêng, không cộng/trừ trùng.

## 5. Bắn Cá
Test cả Website và Mobile.
- Cá thường nhỏ hơn rõ ràng.
- Cá cao cấp lớn vừa phải.
- Boss/jackpot fish vẫn lớn để phân biệt.
- Hitbox khớp ảnh, không có ô vuông lạ.

## 6. Jewel/Đào Đá
- Chạy SQL bước 0.
- Mở DevTools Network.
- Start, click, cash out; chơi thêm một ván đến khi đá vỡ.

Kết quả:
- `/api/gamedt/jewel/start` trả 200.
- Không còn `CK_game_sessions_status`.
- Start lỗi History thì không trừ CHIP.
- Start thành công chỉ trừ một lần.
- Không còn lock timeout 1222 trong luồng bình thường.
- Session chuyển `STARTED` → `ENDED`.

```sql
USE CasinoSimPlatform_History;
SELECT TOP 20 id, user_id, game_id, status, started_at, ended_at
FROM game.game_sessions
ORDER BY id DESC;
```

## 7. OTP rút tiền
- Gửi OTP cho tài khoản có email.
- Nhập sai một lần rồi nhập đúng.
- Kiểm tra mật khẩu đăng nhập không đổi.

Kết quả:
- Purpose là `WITHDRAW`.
- OTP sống 5 phút, tối đa 5 lần sai.
- App Password có khoảng trắng vẫn được chuẩn hóa.
- Gửi OTP không thay đổi mật khẩu.

```sql
USE CasinoSimPlatform_Core;
SELECT TOP 20 id, user_id, channel, purpose, expires_at, consumed_at, attempt_count
FROM core.otp_requests
ORDER BY id DESC;
```

## 8. IP lịch sử bảo mật
- Đăng nhập/register local rồi mở Lịch sử bảo mật.
- Localhost phải hiện `127.0.0.1`, không còn `0:0:0:0:0:0:0:1`.
- Khi có proxy, dùng `X-Forwarded-For`/`X-Real-IP`.

## 9. Me Center
Sidebar không còn:
- **Lịch sử lãi lỗ**
- **Tự hoàn tiền**
- **Giới thiệu nhận thưởng**

Các URL cũ `/me/profitloss`, `/me/cashback`, `/me/referral` phải redirect về `/me/center`.

## 10. Hoàn tiền theo tiền thua
Không cần field “tiền thua” riêng. Backend tính:

`netLoss = tổng cược - tổng payout`

Dùng:
- History `game.bets`, `game.bet_items`
- Core `promo.promotion_claims`
- Ledger loại `CASHBACK`

Kết quả:
- Chỉ hoàn khi `netLoss > 0`.
- Tỷ lệ lấy từ rule JSON.
- Không cộng claim trùng.
- UI Tự hoàn tiền đã bỏ theo yêu cầu, backend/dữ liệu vẫn giữ.

## 11. Điểm VIP khi nạp
- Ghi `vip_points`.
- Nạp thành công.
- Refresh callback VNPAY nhiều lần.

Kết quả:
- Điểm tăng theo CHIP gốc, không tính bonus.
- Một đơn chỉ cộng một lần.
- Tier ưu tiên `VIP0..VIP10`, không gán nhầm tier legacy.

```sql
USE CasinoSimPlatform_Core;
SELECT u.id, u.username, uv.vip_points, vt.code, vt.name
FROM core.users u
LEFT JOIN promo.user_vip uv ON uv.user_id=u.id
LEFT JOIN promo.vip_tiers vt ON vt.id=uv.vip_tier_id
WHERE u.username=N'TEN_DANG_NHAP';

SELECT TOP 20 deposit_order_id, event_type, raw_payload, created_at
FROM payment.deposit_events
WHERE event_type=N'VIP_POINTS_GRANTED'
ORDER BY id DESC;
```

## 12. Admin Game Config Center
- Panel sáng dùng chữ đen/dark.
- Header tối và tab active vẫn chữ trắng.
- Không còn chữ trắng trên nền trắng.
- Nút, badge và trạng thái vẫn rõ.

## 13. VNPAY có khuyến mãi
- Chọn Weekend Cashback 5%, thanh toán sandbox thành công.
- Không còn HTTP 500 ở `/payment/vnpay/return`.
- CHIP gốc, thưởng thanh toán, thưởng promo đúng.
- Callback lặp không cộng CHIP/điểm VIP hai lần.
- Settlement promo lỗi riêng không rollback đơn nạp gốc.

## 14. Log cuối
Không được còn:
- `CK_game_sessions_status`
- `/api/gamedt/jewel/start 500`
- `No converter ... application/javascript`
- `Lock request time out period exceeded` trong Jewel bình thường
- SMTP 535 khi dùng đúng Gmail App Password

Warning Hibernate composite ID lúc khởi động là vấn đề riêng, không phải nguyên nhân của nhóm lỗi trên.
