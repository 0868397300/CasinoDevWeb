# Fix Bắn Cá 2026-07-15 — giữ nguyên đồ họa, sửa runtime

- Giữ nguyên sprite cá cinematic, 12 frame/7 lát thân, background HD và toàn bộ hiệu ứng.
- Sửa lỗi `prewarmFishFrames is not a function`: cache-bust module con, kiểm tra helper và fallback an toàn.
- Cá được render ngay; prewarm frame chạy theo idle queue nên không chặn màn hình đầu tiên.
- Nội suy Hermite trễ 120 ms giữa snapshot 4 Hz, có giới hạn tangent và extrapolation.
- Không thay đổi logic cá chết, payout, jackpot hoặc database.
