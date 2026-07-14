# Baccarat Web + Mobile hoàn chỉnh (2026-07-15)

## Website
- Bố cục bàn Baccarat được làm lại theo viewport, không tràn khỏi khung hình.
- Bài Player/Banker lớn hơn, dealer và bàn chơi sáng rõ hơn.
- Cụm road map, cửa cược và thanh chip tự co theo màn hình.
- Sảnh bàn Baccarat cũng được làm mới và responsive.
- Giữ nguyên id DOM, API và logic JavaScript cũ để không ảnh hưởng nghiệp vụ.

## Mobile API
- GET `/api/mobile/games/baccarat/tables`
- GET `/api/mobile/games/baccarat/tables/{roomCode}/state`
- POST `/api/mobile/games/baccarat/tables/{roomCode}/bets`

Mobile dùng trực tiếp `BaccaratAiService`, vì vậy bài, phase, cược, ví, thắng thua và settlement đều do server xử lý.

## SQL
Không cần chạy thêm SQL cho thay đổi này.
