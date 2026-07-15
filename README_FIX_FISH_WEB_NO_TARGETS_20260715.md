# Fix Fish Web no fish 2026-07-15

- Bổ sung renderer cá procedural nội bộ bằng SVG/DOM khi PixiJS hoặc GSAP CDN không tải được.
- Nếu Pixi procedural gặp lỗi runtime, game tự chuyển sang renderer nội bộ thay vì để bàn trống.
- Renderer dự phòng vẫn nội suy tọa độ server, bơi/quẫy đuôi, hiển thị nhiều loại sinh vật, đạn từ miệng súng và hiệu ứng kỹ năng cơ bản.
- Không thay đổi logic cá chết, payout, jackpot hoặc số dư ở Spring.
