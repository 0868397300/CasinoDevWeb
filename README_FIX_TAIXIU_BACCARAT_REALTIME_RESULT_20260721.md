# Fix Tài Xỉu + Baccarat realtime (2026-07-21)

## Tài Xỉu
- Popup chỉ mở khi cược của người chơi đã SETTLED và chênh lệch chip khác 0.
- Không còn popup `±0 chip` từ snapshot REVEAL/PLACED hoặc thông báo lỗi thao tác.
- Lỗi cược sát giờ hiển thị trong status bar, không giả làm popup kết quả.
- Lịch sử gần chuyển sang một hàng cuộn ngang, không còn lộ hàng thứ hai/bể panel.
- Bỏ SockJS ở trang Tài Xỉu; dùng STOMP trên WebSocket native `/game-ws-native`, polling chỉ là fallback.

## Baccarat
- Bỏ SockJS ở bàn Baccarat; dùng WebSocket native.
- Gộp snapshot DOM theo animation frame, không render lặp toàn bộ bàn khi packet đến dồn.
- Backend chỉ dựng/phát một snapshot phòng trong mỗi nhịp và lobby phát tối đa 1 lần/giây.
- Scheduler 400ms để bắt đủ các mốc lật bài.
- Tách rõ: lá 1/2, kiểm tra lá 3, Tay con rút lá 3, Nhà cái rút lá 3, rồi mới đọc kết quả.
- Giọng dealer dùng hàng đợi; không gọi `speechSynthesis.cancel()` khi câu mới tới.
- Tổng hợp leaderboard chạy nền, không chặn trả kết quả Baccarat.

Không cần thay đổi SQL.
