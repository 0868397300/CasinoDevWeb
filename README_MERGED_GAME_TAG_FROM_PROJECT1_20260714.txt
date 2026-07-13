ĐÃ GỘP TÍNH NĂNG LỌC GAME THEO TAG TỪ PROJECT 1 VÀO PROJECT 2

Phần đã gộp:
- Trang chủ có tab Tất cả / Hot / Mới / Jackpot ngay dưới khuyến mãi.
- Trang danh mục và trang sảnh provider lọc game theo tag.
- Popup sảnh game ở trang chủ lọc theo tag và hiển thị badge tag trên card.
- API kiểm tra: /api/game-tags
- API game trả tagCodes và tagNames.
- Sửa xóa GameTagMap để chỉ xóa đúng tag của đúng game.
- Giữ nguyên phần phân trang, layout My Center và phần admin lọc game theo tag của project 2.

SQL hiện tại đã có game.game_tags và game.game_tag_map.
Nếu cần dữ liệu mẫu đầy đủ, chạy: db/game_tag_filter_patch_20260714.sql

Sau khi mở STS:
1. Maven > Update Project (Alt+F5), chọn Force Update.
2. Project > Clean.
3. Run As > Spring Boot App.
4. Mở http://localhost:8080 và Ctrl+F5.
