# Bắn Cá procedural + realtime low latency

## Thay đổi chính
- Cá trong bàn chơi được vẽ procedural bằng PIXI Graphics: thân, đuôi, vây, mắt, vảy, xúc tu và các khớp chuyển động riêng; không còn dùng ảnh tĩnh làm thân cá trong gameplay.
- Spring là nguồn trạng thái duy nhất: vị trí, vận tốc, cá chết, payout và jackpot.
- Mô phỏng cá 20 Hz; broadcast snapshot gọn 4 Hz; client nội suy ở tốc độ màn hình.
- Cá spawn từ trái, phải, trên và dưới; có vận tốc, hướng, kiểu hoạt ảnh và palette riêng.
- Đạn web lấy đúng tọa độ DOM của miệng pháo.
- Phản hồi bắn mobile không truy vấn lại wallet/session lần hai; wallet id và session stats được cache theo người chơi trong phiên phòng.
- WebSocket có thread pool/buffer riêng; HTTP bật gzip, keep-alive server, virtual threads, Hikari và scheduler pool.

## Nguyên tắc bảo mật nghiệp vụ
Client chỉ dự đoán hình ảnh đạn để giảm cảm giác trễ. Spring vẫn quyết định chi phí đạn, hit/kill, payout, jackpot và cập nhật ví.

## Chạy
1. Project -> Clean trong STS.
2. Khởi động lại Spring Boot.
3. Mở game và nhấn Ctrl+F5 để bỏ cache JS cũ.

Không cần chạy thêm SQL.
