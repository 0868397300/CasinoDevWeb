# VNPAY sandbox - ghi chú cài nhanh

1. Chạy database gốc của bạn như bình thường.
2. Chạy thêm file:
   - `db/VNPay_Sandbox_Deposit_Patch_20260313.sql`
3. Đảm bảo app đang trỏ vào DB `CasinoSimPlatform_Core`.
4. Vào `/me/deposit` để test luồng nạp VNPAY.
5. Nếu test local:
   - Return URL có thể dùng `http://localhost:8080/payment/vnpay/return`
   - IPN URL từ server VNPAY sẽ không gọi được vào localhost nếu bạn chưa public bằng domain/tunnel.
6. Với local dev, code đã có fallback ở Return URL để dễ test nhanh.
7. Khi deploy thật, đổi lại `return_url` và `ipn_url` trong `payment.payment_gateway_configs` sang domain public của bạn.

## Mã test VNPAY sandbox
Tham khảo môi trường sandbox VNPAY để dùng thẻ/tài khoản test.
