# Mobile API - Task 4

## Endpoint

### Health

```http
GET /api/mobile/health
```

### Dữ liệu layout tổng

```http
GET /api/mobile/home
```

API tái sử dụng `HomeService` của Website, vì vậy không tạo dữ liệu mobile
riêng và không cho Flutter kết nối SQL Server trực tiếp.

## Nguồn database

### CasinoSimPlatform_Core

- `core.users`
- `game.game_categories`
- `game.game_providers`
- `game.games`
- `game.game_assets`
- `game.jackpot_pools`
- `promo.promotions`

### CasinoSimPlatform_History

- `game.game_rounds`
- `game.bets`

History được dùng để tính số vòng, số cược, tổng chip cược trong ngày và xếp
game hot theo tổng cược 7 ngày. Nếu chưa có lịch sử, backend dùng game mới làm
fallback để layout vẫn hiển thị.

## Chạy backend

```powershell
.\mvnw.cmd spring-boot:run
```

Kiểm tra:

```text
http://localhost:8080/api/mobile/health
http://localhost:8080/api/mobile/home
```

Điện thoại thật truy cập bằng IP laptop:

```text
http://IP_LAPTOP:8080/api/mobile/home
```

Nếu điện thoại không truy cập được, kiểm tra cùng Wi-Fi và cho phép Java qua
Windows Firewall.
