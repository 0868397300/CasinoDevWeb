# Bắn Cá – Website responsive và API Mobile

## Phần đã hoàn thiện

- Sảnh website được làm lại responsive, hiển thị đúng scene, bet step, min/max cannon level từ `game.fish_room_configs`.
- Bàn chơi website chạy toàn màn hình, HUD trên, kỹ năng bên phải, ví/cấp pháo/thanh năng lượng ở dưới.
- Giao diện tự thu gọn theo chiều rộng và chiều cao màn hình.
- Mobile API dùng lại `FishArcadeService`, không tạo engine riêng ở Flutter.
- Cấu hình phòng được đọc từ database và được refresh khi cấu hình thay đổi.
- Chi phí đạn được server tính bằng `bet_step × cannon_level`; giá client gửi lên không được tin cậy.
- Cá chết, payout, jackpot, debit/credit ví và lịch sử đều do Spring Boot xử lý.
- Response kỹ năng trả danh sách `victimIds` do server xác định để website/mobile chỉ phát hiệu ứng đúng mục tiêu.

## API Mobile

- `GET /api/mobile/games/fish/rooms`
- `POST /api/mobile/games/fish/rooms/{roomCode}/join`
- `GET /api/mobile/games/fish/rooms/{roomCode}/state`
- `POST /api/mobile/games/fish/rooms/{roomCode}/fire`
- `POST /api/mobile/games/fish/rooms/{roomCode}/cannon`
- `POST /api/mobile/games/fish/rooms/{roomCode}/auto`
- `POST /api/mobile/games/fish/rooms/{roomCode}/lock`
- `POST /api/mobile/games/fish/rooms/{roomCode}/target`
- `POST /api/mobile/games/fish/rooms/{roomCode}/skill`

## Cách chạy

1. Mở project trong STS.
2. Chọn `Project -> Clean`.
3. Khởi động lại Spring Boot.
4. Mở lại game và nhấn `Ctrl + F5` để xóa cache CSS/JS.

Không cần chạy thêm SQL khi database hiện tại đã có `game.fish_room_configs` và các phòng `FISH_R01` đến `FISH_R06`.
