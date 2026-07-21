# Fix Trung tâm nhận thưởng - 2026-07-20

## CasinoWeb

- Sửa lỗi Thymeleaf tại `/me/rewards` do `Math.min(Integer, Long)` bị SpringEL xem là mơ hồ.
- Tính sẵn `depositPercent` và `wagerPercent` trong `MissionRewardService`, luôn giới hạn 0..100.
- Template chỉ nhận phần trăm đã chuẩn hóa, không tự chia số hoặc gọi overload `Math.min`.
- API Mobile trả thêm `depositPercent` và `wagerPercent` nhưng vẫn giữ nguyên toàn bộ field cũ.
- API Jackpot kiểm tra sự tồn tại của `game.jackpot_wins` trước khi đọc, nên database History rút gọn thiếu bảng này không làm log lỗi SQL lặp lại.

Không cần sửa SQL cho lỗi Thymeleaf này.
