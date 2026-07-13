# Bản gộp giao diện và nghiệp vụ rút tiền

Đã gộp trực tiếp vào project người dùng gửi:

- Giao diện rút tiền dạng gọn, không nhúng lịch sử rút trong trang `/me/withdraw`.
- Tài khoản chưa liên kết ngân hàng khi vào `/me/deposit` hoặc `/me/withdraw` sẽ chuyển sang `/me/bank`.
- Backend cũng chặn tạo URL VNPAY và tạo lệnh rút khi chưa liên kết ngân hàng.
- Giới hạn rút tối thiểu 100 CHIP, tối đa 999.999 CHIP mỗi lần.
- Nút **Tất cả** lấy giá trị nhỏ hơn giữa số dư khả dụng và 999.999 CHIP.
- Kiểm tra giới hạn ở cả giao diện, gửi OTP và backend tạo lệnh.
- Lịch sử rút vẫn còn trong mục **Lịch sử giao dịch**, chỉ bỏ khỏi trang rút tiền.

Không cần chạy thêm SQL cho phần thay đổi này.
