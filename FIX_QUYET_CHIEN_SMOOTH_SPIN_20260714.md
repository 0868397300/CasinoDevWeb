# Quyết Chiến - smooth spin / explosion patch

Các file chính đã sửa:
- `src/main/resources/static/client/js/quyet-chien.js`
- `src/main/resources/static/client/css/quyet-chien.css`
- `src/main/resources/static/client/js/qc-effects.js`
- `src/main/resources/templates/client/pages/games/quyet-chien.html`

Thay đổi:
- Bỏ cách dựng lại toàn bộ 30 ô sau mỗi 38-48 ms gây khựng.
- Dùng 5 reel track chạy bằng GPU transform và Web Animations API.
- Mỗi reel giảm tốc, dừng lệch nhịp, overshoot nhẹ rồi trở về đúng kết quả.
- Kết quả thật được vẽ dưới overlay trước khi overlay mờ đi nên không còn snap ở cuối.
- Tăng hiệu ứng nứt, vòng shockwave, mảnh vàng và coin khi nổ.
- Đổi version asset trong template để tránh trình duyệt giữ cache JS/CSS cũ.
