# Bắn Cá website – cinematic sprites & realtime optimized (2026-07-15)

## Thay đổi chính
- Cá dùng sprite PNG đã làm sạch/nâng độ phân giải và AnimatedSprite body-wave đã cache.
- Bỏ renderer procedural gây lỗi runtime và hình cá dạng vector thô.
- Background đại dương HD mới, giảm blur GPU nặng.
- Súng dùng đúng cùng asset với Flutter; turret quay riêng, muzzle là node vật lý ở đầu nòng.
- Đạn xuất phát từ `getBoundingClientRect()` của muzzle sau khi turret xoay.
- Fire acknowledgement chỉ cập nhật trạng thái người chơi; WebSocket giữ quyền cập nhật tọa độ cá để tránh giật lùi.
- Nội suy 360 ms có latency compensation; Pixi DPR giới hạn 1.5.
- Spring vẫn quyết định trúng, cá chết, payout, jackpot và số dư.

## Chạy
- STS: `Project -> Clean`
- Dừng tiến trình Spring Boot cũ, chạy lại.
- Trình duyệt: `Ctrl + F5`.
