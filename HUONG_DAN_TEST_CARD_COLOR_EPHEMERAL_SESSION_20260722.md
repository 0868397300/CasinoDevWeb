# Test màu card và phiên tạm thời

## Game Config
1. Chạy Spring Boot và mở Admin > Trung tâm cấu hình game.
2. Nhấn Ctrl+F5.
3. Cột Game có card xanh dương/xanh lá/vàng/tím nhạt xen kẽ.
4. Bản được phép dùng có nền xanh lá; bản nháp có nền vàng; bản đang chọn có nền tím.
5. Workbench có từng nhóm A/B/C/D mang màu khác nhau.

## Website đóng là hết phiên
1. Đăng nhập web.
2. Đóng tab hoặc cửa sổ.
3. Chờ khoảng 3 giây.
4. Mở lại trang: phải chuyển về đăng nhập.
5. Refresh hoặc chuyển trang nội bộ bình thường không bị đăng xuất.

## Mobile không lưu token
1. Đăng nhập app.
2. Tắt hẳn tiến trình app rồi mở lại.
3. App phải hiện màn đăng nhập.
4. Phiên cũ của cùng thiết bị được backend thay thế khi đăng nhập lại; thiết bị khác vẫn bị chặn.
