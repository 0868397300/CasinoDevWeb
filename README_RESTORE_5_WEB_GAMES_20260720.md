# Khôi phục 5 game Website - 2026-07-20

Bản này được ghép trên CasinoWeb(14), chỉ khôi phục module game từ các bản đã hoàn thiện trước đó và giữ nguyên nhiệm vụ/Admin/API hiện tại.

## Đã khôi phục

- Đường Mạt Chượt: scatter/free-spin/retrigger, hiệu ứng cascade và layout đã hoàn thiện.
- Quyết Chiến: lưới vuông 6x6, reel chuyển động mượt, nổ/cascade, Free Spins và khung game hoàn chỉnh.
- Baccarat: sảnh phòng lấy từ database, fallback khi realtime chậm, layout sảnh và bàn responsive.
- Tài Xỉu: giữ bộ giao diện/hiệu ứng hoàn chỉnh hiện có, popup thắng/thua, lắc/mở bát, cache-bust mới.
- Bắn Cá: renderer chuyển động độc lập, hiệu ứng/cannon/skill và layout hoàn chỉnh.

Toàn bộ CSS/JS được đổi version `20260720restore5games1` để trình duyệt không dùng cache cũ.

## Bắt buộc sau khi import

1. Stop Spring Boot cũ.
2. Project -> Clean.
3. Maven -> Update Project.
4. Run As -> Spring Boot App.
5. Trình duyệt nhấn Ctrl + F5.

Không cần chạy lại SQL cho phần khôi phục giao diện/hiệu ứng game này.
