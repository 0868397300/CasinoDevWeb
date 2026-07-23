# Hướng dẫn test bản sửa tổng hợp 2026-07-24

## Những phần được giữ nguyên
- Mission mới và nhận thưởng.
- Game Config Center tiếng Việt, workflow phiên bản an toàn, layout Control Room và card màu.
- Layout/hiệu ứng game Máy bay mới.
- Dashboard chỉ System Admin.

## 1. Test phiên website
1. Dừng Spring Boot cũ, xóa `target`, chạy project mới.
2. Đăng nhập `okzal2509`.
3. Chuyển sang tab Chrome khác, thu nhỏ trình duyệt, quay lại: không được logout.
4. Đi qua VNPay rồi quay lại: HttpSession hợp lệ được tự gia hạn, không phải đăng nhập lại.
5. Đóng hẳn tab/cửa sổ Casino. Khóa WEB được rút lease còn 8 giây và job server dọn định kỳ.
6. Mở lại, đăng nhập cùng máy: phiên cũ cùng device được thay thế, không báo đăng nhập ở nơi khác.
7. Bấm Logout: phiên WEB bị xóa ngay.

Lưu ý: khi Spring Boot khởi động lại, khóa WEB cũ được xóa vì HttpSession cũ không còn hợp lệ.

## 2. Test Admin
1. Đăng nhập `okzal1`.
2. Vào Dashboard và Game Config Center.
3. Logout rồi login lại 3 lần.
4. Không được reload vòng lặp.
5. Role khác không thấy Dashboard và nhập `/admin/dashboard` phải bị chặn.

## 3. Test Máy bay website
1. Mở `CRASH_01`, quan sát ít nhất 2 vòng không cược.
2. Đặt cược thủ công, để máy bay rơi.
3. Đặt cược và bật Auto cashout 2.00x.
4. Thử cashout thủ công.
5. Engine phải luôn chuyển: Nhận cược -> Đang bay -> Đã rơi -> Vòng mới.
6. Nếu một vé DB bị lock/lỗi, multiplier và vòng tiếp theo vẫn phải chạy.

Các thay đổi chống đứng engine:
- Scan auto cashout dùng READPAST; settle dùng NOWAIT.
- Một bet lỗi không dừng toàn room.
- WebSocket broadcast lỗi không reset engine.
- Complete round idempotent, không chèn trùng lịch sử.
- Polling snapshot website mỗi 2 giây.

## 4. Cách chạy sạch
- Import project vào thư mục mới, không chép đè project cũ.
- `Project -> Clean`.
- `Maven -> Update Project`.
- Chạy Spring Boot.
- Chrome DevTools -> Network -> Disable cache -> `Ctrl + Shift + R`.
