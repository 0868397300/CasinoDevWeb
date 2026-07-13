# Lọc game theo tag - đã bổ sung

## Đã làm

- Đọc tag đang bật từ `game.game_tags` (`code`, `name`, `active`).
- Đọc quan hệ game-tag từ `game.game_tag_map`.
- Hiển thị thanh tab `Tất cả / Hot / Mới / Jackpot` theo dữ liệu thật trong SQL.
- Lọc đồng thời với ô tìm kiếm và sắp xếp A-Z/Cược thấp/Mới nhất.
- Có trên:
  - Trang danh mục: `/categories/{categoryId}`
  - Trang sảnh provider: `/lobbies/{providerId}/games`
  - Popup sảnh game ở trang chủ.
- API kiểm tra tag: `/api/game-tags`.
- API game sảnh đã trả thêm `tagCodes` và `tagNames`.
- Sửa lỗi xóa một GameTagMap nhưng trước đây có thể xóa tag đó khỏi nhiều game.
- Phân trang kết quả lọc tag: 10 game/trang ở trang chủ, trang danh mục và trang sảnh provider; đổi tag/tìm kiếm/sắp xếp sẽ tự quay về trang 1.

## Chạy SQL

### Cách 1 - đang dùng database hiện tại

Chạy file:

`db/game_tag_filter_patch_20260714.sql`

File chạy lặp lại được, không tạo tag/mapping trùng.

### Cách 2 - tạo database lại từ đầu

Dùng file full SQL đã được cập nhật trong thư mục `db`.

## Kiểm tra SQL

```sql
USE CasinoSimPlatform_Core;
GO

SELECT id, code, name, active
FROM game.game_tags
ORDER BY id;

SELECT
    g.id AS game_id,
    g.code AS game_code,
    g.name AS game_name,
    t.code AS tag_code,
    t.name AS tag_name
FROM game.game_tag_map m
JOIN game.games g ON g.id = m.game_id
JOIN game.game_tags t ON t.id = m.tag_id
ORDER BY t.id, g.id;
```

## Gắn tag trong admin

1. Đăng nhập admin.
2. Vào danh sách game: `/admin/gameAdmin`.
3. Ở game cần chỉnh, bấm `GameTagMap`.
4. Bấm `Add game tag map`.
5. Chọn một hoặc nhiều tag rồi bấm `Save`.
6. Trở lại trang người chơi và nhấn `Ctrl + F5`.

## Kiểm tra giao diện

1. Mở một trang danh mục, ví dụ `/categories/2`.
2. Phía dưới ô tìm game sẽ có thanh tag giống mẫu: `Tất cả`, `Hot`, `Mới`, `Jackpot`.
3. Bấm `Hot`: chỉ game có mapping với tag code `HOT` còn hiển thị.
4. Nhập từ khóa tìm game trong lúc đang chọn `Hot`: hai bộ lọc hoạt động cùng lúc.
5. Bấm `Tất cả`: danh sách trở về toàn bộ game.
6. Mở trang chủ, bấm vào một sảnh provider: popup cũng có thanh lọc tag.

## Kiểm tra API

- `/api/game-tags`
- `/api/lobbies/2/games/direct?categoryId=2`

Trong dữ liệu game phải thấy:

```json
{
  "tagCodes": "HOT,NEW",
  "tagNames": "Hot,Mới"
}
```
