# Hướng dẫn test bản sửa Crash lock + lịch sử Tài Xỉu

## Máy bay
1. Khởi động SQL Server và Spring Boot mới.
2. Mở Máy bay trên web và mobile.
3. Đặt cược thủ công và auto cashout ít nhất 10 ván.
4. API đặt cược phải trả 200, không còn SQL Server error 1222 tại `game.bet_items`.
5. Kiểm tra ví chỉ trừ đúng một lần và ván vẫn chuyển liên tục.

## Tài Xỉu
1. Chờ một ván có tổng 11-17: lịch sử phải ghi Tài.
2. Chờ một ván có tổng 4-10: lịch sử phải ghi Xỉu.
3. Bộ ba phải ghi Bão.
4. Kiểm tra cả website và mobile.
