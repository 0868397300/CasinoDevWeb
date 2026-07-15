# Test chức năng gói nạp nhanh trên Mobile

## 1. Chuẩn bị database

Nếu database đã có dữ liệu, chạy file patch trong project Spring:

```text
db/deposit_packages_quick_ui_patch_20260713.sql
```

Nếu tạo lại database từ đầu, chạy file:

```text
db/CasinoSimPlatform_Core_FullDATA_room_members_presence_mobile_quick_deposit.sql
```

Dữ liệu mẫu dùng tỷ giá `1 CHIP = 1.000 VND`. Tổng nhận luôn bằng:

```text
chip_amount + bonus_chip
```

## 2. Chạy Spring Boot

Mở `CasinoWeb`, kiểm tra VNPAY SANDBOX tại:

```text
http://localhost:8080/admin/payments/configs
```

Sau đó chạy backend cổng `8080`.

## 3. Chạy Flutter trên điện thoại USB

```powershell
cd D:\projects\CasinoApp
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" reverse tcp:8080 tcp:8080
& "D:\flutter\bin\flutter.bat" pub get
& "D:\flutter\bin\flutter.bat" run --dart-define-from-file=env/dev-phone-hoang.json
```

Nếu Flutter nằm ở thư mục khác, thay `D:\flutter` bằng đường dẫn thật.

## 4. Thao tác kiểm tra

1. Đăng nhập tài khoản đã liên kết ngân hàng trên Website.
2. Mở tab **Ví chip**.
3. Nhấn card **Nạp Tiền**.
4. Kiểm tra chỉ các gói `is_active = 1` được hiển thị, sắp xếp theo giá tăng dần.
5. Chọn một gói và kiểm tra `CHIP gốc`, `CHIP thưởng`, `Tổng nhận`.
6. Chọn VNPAY QR, Banking hoặc Thẻ quốc tế.
7. Nhấn **Nạp Tiền Ngay**, xác nhận và hoàn tất thanh toán trên VNPAY SANDBOX.
8. Quay lại app; app tự gọi làm mới ví khi được mở lại.

## 5. Kiểm tra database sau thanh toán

```sql
SELECT TOP 20 id, user_id, package_id, order_code, amount, status,
       gateway, created_at, completed_at, bank_code, vnp_transaction_no
FROM payment.deposit_orders
ORDER BY id DESC;

SELECT TOP 20 id, wallet_id, type, direction, amount,
       ref_type, ref_id, idempotency_key, created_at
FROM wallet.wallet_ledger_entries
WHERE ref_type = N'DEPOSIT_ORDER'
ORDER BY id DESC;
```

Kết quả đúng:

- Tạo đơn: `PENDING`.
- Thanh toán thành công: `SUCCESS`, có `completed_at`.
- Ví chỉ được cộng một lần nhờ `idempotency_key`.
- Số CHIP cộng bằng `chip_amount + bonus_chip` của gói tại thời điểm đối soát.
