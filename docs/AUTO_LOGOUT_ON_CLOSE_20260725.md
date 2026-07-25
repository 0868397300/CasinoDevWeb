# Tự động đăng xuất khi đóng Website/App

- Website dùng heartbeat 10 giây và lease 30 giây.
- Khi tab cuối cùng đóng, `sendBeacon` rút lease còn 6 giây.
- Nhiều tab được phối hợp qua `localStorage`; đóng một tab không làm tab còn lại mất phiên.
- Trình duyệt bị kill/mất điện không thể gửi logout chắc chắn, nên lease server là cơ chế bắt buộc.
- Mobile dùng lease 60 giây; app đang mở gia hạn theo heartbeat 15 giây.
- Mobile giữ token trong RAM, vì vậy tiến trình app bị đóng thì lần mở tiếp theo phải đăng nhập lại.
- Bấm Back tại màn gốc Android sẽ gọi logout rồi mới đóng app.

Không cần thay đổi cấu trúc database.
