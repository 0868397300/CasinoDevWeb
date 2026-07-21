# HƯỚNG DẪN TEST VNPAY SANDBOX TRÊN MOBILE VÀ QUAY LẠI APP

## 1. Luồng đã hoàn chỉnh

1. Flutter gọi `POST /api/mobile/me/deposit/vnpay/create`.
2. Backend tạo một dòng trong `payment.deposit_orders` với:
   - `amount`: giá gói nạp.
   - `status = PENDING`.
   - `selected_promotion_id`: khuyến mãi đã chọn hoặc `NULL`.
3. Nếu người dùng bấm nhiều lần với cùng gói, cùng số tiền và cùng khuyến mãi trong 15 phút, backend trả lại đơn `PENDING` cũ, không tạo dòng trùng.
4. App mở trang thanh toán VNPay Sandbox bằng trình duyệt.
5. Thanh toán xong, VNPay gọi:
   - `/payment/vnpay/mobile-return` đối với giao dịch tạo từ mobile.
6. Backend kiểm tra chữ ký, số tiền và mã đơn:
   - Hợp lệ và thành công: cập nhật `SUCCESS`, cộng CHIP đúng một lần và áp dụng khuyến mãi.
   - Hủy hoặc thất bại: cập nhật `FAILED`, không cộng CHIP.
7. Backend trả deep link `casinoapp://payment/vnpay-return?...`.
8. Android/iOS mở lại Casino App, chuyển tới màn hình Nạp tiền, làm mới trạng thái đơn và số dư ví.

App không dùng deep link để tự quyết định cộng CHIP. Deep link chỉ báo app quay về; dữ liệu thật luôn được tải lại từ backend.

## 2. Chuẩn bị backend

- Chạy Spring Boot tại cổng `8080`.
- Kiểm tra cấu hình `payment.payment_gateway_configs` của VNPay Sandbox:
  - Merchant code đúng.
  - Secret key đúng.
  - Mode là `SANDBOX`.
- Tài khoản test phải liên kết ngân hàng trước khi nạp.
- Database đã có các cột `amount`, `status`, `selected_promotion_id`; không cần thêm cột mới.
- Có thể chạy thêm:

```sql
:r .\db\deposit_orders_duplicate_status_patch_20260717.sql
```

Hoặc mở file patch và chạy trực tiếp trong SSMS để thêm index tối ưu.

## 3. Chạy trên điện thoại Android bằng USB

Mở PowerShell tại máy tính:

```powershell
cd D:\projects\CasinoApp
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" devices
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" reverse tcp:8080 tcp:8080
flutter run
```

Khi đã dùng `adb reverse`, cấu hình Flutter:

```text
API_BASE_URL=http://127.0.0.1:8080
```

Không đóng cửa sổ Spring Boot và không rút cáp USB trong lúc test thanh toán.

## 4. Test thanh toán thành công

1. Đăng nhập trên app.
2. Vào **Ví → Nạp tiền**.
3. Chọn phương thức, gói nạp và tối đa một khuyến mãi.
4. Bấm **Nạp tiền ngay** và xác nhận.
5. App mở VNPay Sandbox.
6. Thực hiện thanh toán thành công.
7. Kết quả mong đợi:
   - Trình duyệt tự mở lại Casino App.
   - App chuyển đến màn hình Nạp tiền.
   - Trạng thái đơn hiển thị `Thành công`.
   - Ví được cộng CHIP đúng một lần.
   - `payment.deposit_orders.status = SUCCESS`.
   - `completed_at`, `vnp_transaction_no`, `bank_code`, `pay_date` được cập nhật.

## 5. Test hủy hoặc thất bại

1. Tạo đơn mới.
2. Trên VNPay bấm hủy hoặc thực hiện tình huống thanh toán lỗi.
3. Kết quả mong đợi:
   - App được mở lại.
   - Đơn hiển thị `Thất bại`.
   - Không cộng CHIP.
   - `payment.deposit_orders.status = FAILED`.

## 6. Test chống bấm nhiều lần

1. Chọn cùng gói và cùng khuyến mãi.
2. Bấm liên tục nút tạo đơn hoặc quay lại rồi bấm lại trước 15 phút.
3. Kết quả mong đợi:
   - Chỉ có một đơn `PENDING` tương ứng.
   - API trả cùng `orderCode` với `duplicate = true`.
   - App báo đã dùng lại đơn đang xử lý.
   - `payment.deposit_events` có `ORDER_REUSED`.

## 7. Test deep link riêng, không cần thanh toán

Khi app đã được cài trên điện thoại Android:

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" shell am start `
  -a android.intent.action.VIEW `
  -d "casinoapp://payment/vnpay-return?orderCode=DEP_TEST&status=SUCCESS&responseCode=00&signatureValid=true&amountMatched=true&message=Test%20quay%20lai%20app"
```

Kết quả mong đợi: Casino App được mở và chuyển tới màn hình Nạp tiền. Lệnh này chỉ test điều hướng; nó không cộng CHIP và không thay đổi database.

## 8. SQL kiểm tra

```sql
SELECT TOP (20)
       id, user_id, package_id, amount, status,
       selected_promotion_id, order_code,
       vnp_transaction_no, bank_code, pay_date,
       created_at, completed_at
FROM payment.deposit_orders
ORDER BY created_at DESC, id DESC;

SELECT TOP (50)
       deposit_order_id, event_type, signature_ok,
       raw_payload, created_at
FROM payment.deposit_events
ORDER BY created_at DESC, id DESC;

SELECT TOP (30)
       wallet_id, type, direction, amount,
       ref_type, ref_id, idempotency_key, created_at
FROM wallet.wallet_ledger_entries
WHERE type = 'DEPOSIT'
ORDER BY created_at DESC;
```

## 9. Lưu ý quan trọng

- Tự động quay lại app áp dụng cho Android/iOS đã cài ứng dụng, không áp dụng cho Flutter chạy trên Chrome.
- Nếu trình duyệt hiện nút **Mở lại Casino App** thay vì tự mở, bấm nút đó một lần.
- Nếu URL trả về dùng `127.0.0.1:8080`, phải chạy `adb reverse tcp:8080 tcp:8080`.
- Nếu dùng IP Wi-Fi của máy tính, điện thoại và máy tính phải cùng mạng và Windows Firewall phải cho phép cổng `8080`.
- Không tự sửa `status = SUCCESS` trong SQL để test cộng CHIP; làm vậy bỏ qua logic idempotency và callback VNPay.
