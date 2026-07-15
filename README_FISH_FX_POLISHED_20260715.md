# Bắn Cá Website – polish chuyển động và hiệu ứng

Bản này giữ nguyên logic ví, trừ đạn, cá chết và payout ở Spring Boot; chỉ mở rộng chuyển động runtime và phần hiển thị:

- Server spawn cá ngẫu nhiên từ cả bốn cạnh màn hình.
- Bổ sung đường bơi ngang, dọc và ARC; giới hạn vùng bơi và tự dọn cá đã ra khỏi sân.
- Website dựng đường Bezier theo hướng spawn để cá bơi tự nhiên hơn.
- Làm lại hiệu ứng ngư lôi, đóng băng, điện kích và vực xoáy với nhiều lớp vòng xung kích, hạt sáng, mảnh băng và tia điện.
- Thêm phản hồi rung/flash có kiểm soát, tối ưu layout cho màn hình thấp.
- Tăng version CSS/JS để tránh trình duyệt giữ cache cũ.

## Chạy kiểm tra

1. `Project -> Clean` trong STS.
2. Khởi động lại Spring Boot.
3. Mở game và nhấn `Ctrl + F5`.
