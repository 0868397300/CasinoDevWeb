# Fix Máy bay lock timeout và lịch sử Tài Xỉu

- Tạo `game.bets`, `game.bet_items`, trừ ví trong cùng một Core transaction trên cùng SQL Server connection.
- Không trộn Core transaction với History transaction khi đặt cược Crash.
- Sửa thừa tham số SQL khi tạo `crash_cashouts`.
- Lịch sử Tài Xỉu tự tính Tài/Xỉu/Bão từ ba viên xúc xắc và tổng điểm.
- Website và mobile có lớp kiểm tra phòng thủ để không hiển thị nhãn lịch sử cũ bị đảo.
