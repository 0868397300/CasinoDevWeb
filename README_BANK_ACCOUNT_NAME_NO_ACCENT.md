# Chuẩn hóa tên chủ tài khoản ngân hàng

## Đã xử lý

- Người dùng vẫn có thể nhập tên tiếng Việt có dấu, ví dụ: `NGUYỄN VĂN B`.
- Trước khi lưu, giao diện hiển thị trước tên chuẩn hóa: `NGUYEN VAN B`.
- Backend luôn lưu tên chủ tài khoản ở dạng KHÔNG DẤU, IN HOA và gộp khoảng trắng thừa.
- Chặn tên có số hoặc ký tự đặc biệt.
- Tên đã khóa vẫn được so sánh sau khi bỏ dấu, nên nhập `NGUYỄN VĂN B` và `NGUYEN VAN B` được hiểu là cùng một tên.
- Dữ liệu cũ có dấu sẽ tự đổi sang không dấu khi người dùng mở trang Nạp tiền, Rút tiền hoặc Quản lý ngân hàng.
- Giao diện trường tên chủ tài khoản được làm lại đồng bộ tông xanh - vàng của website.

## Test nhanh

1. Mở `/me/bank` bằng tài khoản chưa liên kết ngân hàng.
2. Nhập `Nguyễn   Văn B`.
3. Dòng **Tên sẽ lưu** phải hiển thị `NGUYEN VAN B`.
4. Bấm **Liên kết ngân hàng**.
5. Tải lại trang và kiểm tra tên hiển thị là `NGUYEN VAN B`.
6. Thử nhập `NGUYEN VAN B123` bằng request thủ công: backend phải từ chối.

Không cần chạy thêm SQL.
