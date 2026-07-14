# Fix Baccarat lobby rooms - 2026-07-15

- Sảnh web render danh sách phòng ACTIVE trực tiếp từ `game.game_rooms` trước khi JavaScript chạy.
- API/WebSocket chỉ làm nhiệm vụ cập nhật countdown, kết quả và roadmap; lỗi realtime tạm thời không làm sảnh trắng.
- `BaccaratAiService` cô lập lỗi từng phòng và trả snapshot cơ bản thay vì làm hỏng toàn bộ API `/tables`.
- Nút Vào bàn hoạt động cho cả card server-render và card realtime.
- Không cần chạy SQL mới nếu database đã có các phòng T01-T08.
