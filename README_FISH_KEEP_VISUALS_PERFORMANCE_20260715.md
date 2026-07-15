# Bắn Cá — giữ nguyên hiệu ứng đẹp, tối ưu Spring/Web

Bản này được tạo từ `CasinoWeb_fish_cinematic_sprite_optimized_20260715`.
Không thay asset cá, background, súng, CSS hiệu ứng hay số frame body-wave.

## Tối ưu Spring

- Duy trì 30–42 cá, khoảng 33 cá khi có một người chơi.
- Không mô phỏng/broadcast WebSocket cho phòng không có người chơi.
- Realtime không truy vấn/gửi jackpot ở mỗi snapshot.
- Fire/cannon/auto/lock/skill trả action state gọn, không echo 30–42 cá qua HTTP.
- WebSocket tiếp tục là nguồn duy nhất điều khiển tọa độ cá.

## Tối ưu website

- Giữ nguyên 12 frame và 7 lát body-wave của cá.
- Tắt ticker riêng của từng AnimatedSprite; một ticker phòng cập nhật frame cho toàn bộ cá.
- Prewarm frame cho đúng những loài cá đang xuất hiện.
- Gộp nhiều snapshot WebSocket trong cùng frame bằng requestAnimationFrame.
- Realtime chỉ cập nhật HUD nhẹ; không dựng lại help/feed/config mỗi 250 ms.
- Pool đối tượng đạn và vòng va chạm thay vì tạo/hủy liên tục.
- Action response được merge vào player state, không làm giật lùi vị trí cá.
