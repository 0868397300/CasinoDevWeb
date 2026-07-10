USE CasinoSimPlatform_Core;
GO

/*
  CHECK TÍNH NĂNG CLIENT TÁCH VÍ:
  - available_balance = tiền khả dụng, dùng để cược/rút.
  - held_balance      = tiền đang giữ, thường do lệnh rút đang chờ hoặc admin hold.
  - total_balance     = tổng ví hiển thị cho người chơi.
*/

SELECT TOP 50
    u.id AS user_id,
    u.username,
    w.id AS wallet_id,
    w.available_balance,
    w.held_balance,
    w.available_balance + w.held_balance AS total_balance,
    w.updated_at
FROM wallet.wallets w
JOIN core.users u ON u.id = w.user_id
WHERE w.currency_code = N'CHIP'
ORDER BY w.updated_at DESC;
GO

/*
  Muốn test giao diện có tiền đang giữ thì chạy thủ công mẫu dưới đây.
  Đổi @UserId thành user đang đăng nhập client.
  Lưu ý: chỉ dùng để test UI, không dùng trên dữ liệu thật nếu không cần.

DECLARE @UserId BIGINT = 1;
UPDATE wallet.wallets
SET held_balance = 500,
    updated_at = SYSUTCDATETIME()
WHERE user_id = @UserId
  AND currency_code = N'CHIP';
*/
