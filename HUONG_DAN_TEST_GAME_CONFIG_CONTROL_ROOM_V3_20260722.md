# TEST GAME CONFIG CONTROL ROOM V3

## Dấu hiệu chắc chắn đang chạy giao diện mới

1. Phần đầu trang có nền xanh đen và chữ `Game Operations`.
2. Trang Luật vận hành có đúng 3 vùng:
   - Cột trái: danh sách game dạng nút nhỏ.
   - Cột giữa: các phiên bản dạng card, không còn bảng.
   - Cột phải: Workbench chỉnh sửa.
3. Trang Tỷ lệ trả thưởng cũng có 3 vùng tương tự.
4. Trang Triển khai có:
   - Cột trái chọn game.
   - Cột giữa là các runtime card có vạch xanh/vàng.
   - Cột phải tạo lịch.
5. Ba vùng cuộn độc lập trên desktop.

## Sau khi import ZIP

1. Dừng Spring Boot.
2. Xóa project cũ khỏi STS nhưng không xóa workspace nếu vẫn cần.
3. Import project từ ZIP mới.
4. Project > Clean.
5. Chạy Spring Boot.
6. Mở DevTools > Network > bật Disable cache.
7. Nhấn Ctrl + Shift + R.
8. Kiểm tra Network phải tải:
   - `game-config-center.css?v=20260722controlroom3`
   - `game-config-center.js?v=20260722controlroom3`

ZIP này đã loại bỏ thư mục `target` để STS không thể chạy nhầm template đã biên dịch từ bản cũ.
