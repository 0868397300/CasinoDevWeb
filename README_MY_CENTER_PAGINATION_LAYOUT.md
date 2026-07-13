# My Center - Pagination & Layout Update

## Nội dung đã sửa

1. **Lịch sử đặt cược** (`/me/bets`)
   - Phân trang theo `page` và `size`.
   - Có nút số trang, trước/sau.
   - Chọn 10 / 20 / 50 dòng mỗi trang.
   - Giữ nguyên bộ lọc loại game, thời gian, nhà cung cấp và từ khóa khi đổi trang.
   - Hiển thị rõ khoảng dòng hiện tại và tổng số dòng.

2. **Lịch sử giao dịch** (`/me/transactions`)
   - Bổ sung phân trang thật ở service và view model.
   - Có nút số trang, trước/sau và chọn 10 / 20 / 50 dòng.
   - Giữ nguyên tab, thời gian, trạng thái và từ khóa khi đổi trang.
   - Tổng hợp nạp/rút/hoàn được tính trên toàn bộ kết quả sau khi lọc, không chỉ trang hiện tại.

3. **Tài khoản của tôi** (`/me/center`)
   - Làm lại layout đồng bộ tông tối/vàng với lịch sử giao dịch và lịch sử đặt cược.
   - Bổ sung tổng quan số dư khả dụng, tiền giữ, tổng số dư, giao dịch đang xử lý.
   - Hiển thị trạng thái liên kết ngân hàng, mật khẩu rút, đăng nhập gần nhất và các lối tắt.

4. **Quản lý ngân hàng** (`/me/bank`)
   - Đồng bộ màu sắc, card, form, trạng thái và responsive với giao diện My Center mới.
   - Không thay đổi nghiệp vụ khóa tên chủ tài khoản hoặc lưu ngân hàng hiện tại.

## Cách kiểm tra nhanh

- Tạo nhiều hơn 20 dữ liệu cược/giao dịch hoặc chọn 10 dòng/trang để thấy phân trang.
- Thử lọc rồi bấm sang trang 2: URL phải vẫn giữ các tham số lọc.
- Thử chọn 10, 20, 50 dòng ở cuối danh sách.
- Kiểm tra desktop và thu nhỏ trình duyệt để xem responsive.

## Database

Không cần thêm bảng hay chạy SQL mới cho phần sửa này.

## Ghi chú build

File bàn giao không kèm các thư mục build `target` và `bin` cũ để tránh chạy nhầm class/resource đã biên dịch trước khi sửa. Khi mở project, hãy chạy Maven clean/build để tạo lại file build từ source mới.
