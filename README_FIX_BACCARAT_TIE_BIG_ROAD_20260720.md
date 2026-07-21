# Fix Baccarat - kết quả Hòa trên Big Road

Đã sửa phần cầu chính ở góc dưới bên phải:

- Kết quả Hòa được gắn ngay vào kết quả Player/Banker gần nhất bằng dấu chéo xanh và badge T/Tn.
- Badge Hòa ở cột ngoài cùng bên phải không còn bị `overflow: hidden` cắt mất.
- Nếu shoe mới chỉ có kết quả Hòa, Big Road vẫn hiển thị một ô T màu xanh thay vì để trống.
- Khi round vừa SETTLED nhưng History chưa kịp phản hồi, client tạm bổ sung kết quả hiện tại để bảng cầu cập nhật ngay.
- Không thay đổi luật cược, payout hoặc dữ liệu database.

Các file thay đổi:

- `src/main/resources/static/client/js/games/baccarat-room.js`
- `src/main/resources/static/client/css/baccarat-room.css`
- `src/main/resources/templates/client/pages/games/baccarat-room.html`
