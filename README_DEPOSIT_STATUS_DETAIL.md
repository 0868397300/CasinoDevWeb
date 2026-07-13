# Tính năng trạng thái nạp tiền chi tiết

## Trạng thái sử dụng

- `PENDING`: Đơn vừa tạo, đang chờ thanh toán/xác nhận từ VNPAY.
- `SUCCESS`: VNPAY xác nhận thành công, `completed_at` được ghi và CHIP đã cộng vào ví.
- `FAILED`: Người dùng hủy, ngân hàng từ chối hoặc VNPAY trả về giao dịch không thành công. Không cộng CHIP.
- `EXPIRED`: Đơn `PENDING` quá 15 phút. `completed_at` là thời điểm hệ thống đóng đơn.

`selected_promotion_id` được lưu ngay khi tạo đơn để lịch sử luôn biết chính xác khuyến mãi người chơi đã chọn.

## Vị trí kiểm tra trên website

### Người chơi

1. Đăng nhập.
2. Mở `http://localhost:8080/me/deposit`.
3. Chọn gói nạp, phương thức và khuyến mãi rồi bấm **Nạp tiền ngay**.
4. Sau khi quay về từ VNPAY, bấm **Xem chi tiết đơn nạp**.
5. Hoặc mở `http://localhost:8080/me/transactions?tab=deposit&range=7days&status=ALL`.
6. Tại từng đơn, bấm **Xem trạng thái chi tiết** để xem timeline, `completed_at`, gói nạp, khuyến mãi, ngân hàng, mã VNPAY và CHIP thực nhận.

### Admin

- Tổng quan đơn nạp: `http://localhost:8080/admin/payments/deposits`
- Đối soát: `http://localhost:8080/admin/payments/deposits/reconciliation`
- Nhật ký callback/IPN: `http://localhost:8080/admin/payments/events`

Admin có thể lọc `PENDING`, `SUCCESS`, `FAILED`, `EXPIRED`. Nút đồng bộ thủ công chỉ dùng sau khi đã đối soát VNPAY; hệ thống cho phép đồng bộ đơn `PENDING` hoặc `EXPIRED` và có chống cộng CHIP hai lần bằng idempotency key.

## SQL

Với database đang dùng, chạy file:

`db/deposit_order_status_detail_patch.sql`

Patch không xóa dữ liệu. Nó chuẩn hóa CHECK status, điền `completed_at` cho dữ liệu terminal cũ, chuyển đơn chờ quá 15 phút thành `EXPIRED`, kiểm tra FK khuyến mãi và tạo index lịch sử.
