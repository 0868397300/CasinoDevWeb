# Fix Tài Xỉu realtime, 409 và delay kết quả

## Nguyên nhân đã xử lý

1. Backend phát cùng một trạng thái phòng nhiều lần trong một nhịp và lặp lại nhiều truy vấn History/Core.
2. Scheduled loop dùng `fixedDelay=1000`, nên thời gian xử lý DB bị cộng thêm vào nhịp phát kế tiếp.
3. Khi đóng cược, backend xử lý payout và rebuild leaderboard đồng bộ trước khi gửi trạng thái REVEAL.
4. Client chỉ dựa vào `countdownSeconds` cũ, vì vậy có thể vẫn hiện còn giờ trong khi server đã khóa cược.
5. SockJS gắn unload handler làm Chrome báo Permissions Policy warning.

## Thay đổi

- Tick phòng 500 ms theo `fixedRate`.
- Chỉ phát lobby 1 lần/giây và không phát trùng room state.
- Cache thống kê ngắn hạn để giảm truy vấn lặp.
- Phát phase REVEAL trước khi xử lý payout.
- Rebuild leaderboard chạy ở background, không chặn kết quả game.
- Trả `serverTimeEpochMs`, `phaseEndsAtEpochMs`, `bettingOpen`.
- Client đếm ngược theo deadline tuyệt đối của server.
- Khóa nút đặt cược trước 900 ms cuối để tránh request đến trễ.
- Gửi `expectedRoundId` để không ghi vé vào vòng mới.
- 409 do khóa cược được xử lý như đồng bộ vòng mới, không ghi console error.
- Dùng WebSocket native `/game-ws-native`; SockJS chỉ là fallback.

## Không thay đổi

- Tỷ lệ cược/payout.
- Dữ liệu SQL.
- Layout và hiệu ứng Tài Xỉu.
- API cũ dành cho Mobile; các field mới chỉ là field bổ sung.
