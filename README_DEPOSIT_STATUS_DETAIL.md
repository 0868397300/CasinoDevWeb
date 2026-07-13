# Trạng thái nạp tiền chi tiết

## Trạng thái

- `PENDING`: đơn vừa tạo, đang chờ thanh toán/xác nhận VNPAY.
- `SUCCESS`: VNPAY hoặc admin đối soát xác nhận thành công; `completed_at` được ghi và CHIP đã cộng vào ví.
- `FAILED`: người dùng hủy, ngân hàng từ chối hoặc VNPAY trả về giao dịch không thành công; không cộng CHIP.
- `EXPIRED`: đơn `PENDING` quá 15 phút; `completed_at` là thời điểm hệ thống đóng đơn và không cộng CHIP.

`selected_promotion_id` được lưu ngay khi tạo đơn để lịch sử biết chính xác khuyến mãi người chơi đã chọn, kể cả sau này chương trình thay đổi.

## Phần đã hoàn thiện

- Lưu `selected_promotion_id` lúc tạo đơn.
- Cập nhật `completed_at` cho `SUCCESS`, `FAILED`, `EXPIRED`.
- Lưu `vnp_transaction_no`, `bank_code`, `pay_date` từ callback VNPAY.
- Tự chuyển đơn chờ quá 15 phút sang `EXPIRED` mỗi phút.
- Ghi event `STATUS_EXPIRED`, `STATUS_SUCCESS`, `STATUS_FAILED`, `STATUS_SUCCESS_MANUAL` vào `payment.deposit_events`.
- Trang người chơi có timeline và chi tiết gói nạp, khuyến mãi, ngân hàng, CHIP thực nhận.
- Admin lọc được `PENDING`, `SUCCESS`, `FAILED`, `EXPIRED` và xem chi tiết đơn.
- Chống cộng CHIP hai lần bằng idempotency key, kiểm tra theo `DEPOSIT_ORDER` và unique filtered index ở database.

## SQL cần chạy

Chạy file:

`db/deposit_order_status_detail_patch.sql`

Patch có thể chạy nhiều lần, không xóa dữ liệu đơn nạp cũ.

## Hướng dẫn test

Xem file:

`HUONG_DAN_TEST_TRANG_THAI_NAP_CHI_TIET.txt`
