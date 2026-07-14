# Cashback theo game, không đổi cấu trúc database

Bản này bổ sung nhiệm vụ hoàn trả dựa trên **tổng cược** và **thua ròng** theo từng game.

- Dùng `promo.promotions`, `promo.promotion_rules`, `promo.promotion_claims` hiện có.
- Cộng thưởng qua `wallet.wallet_ledger_entries` hiện có.
- Đọc cược từ History DB: `game.bets`, `game.bet_items`, `game.game_rounds`.
- Không tạo bảng, không thêm cột, không chạy migration.
- Hoàn trả game nào phải cược đủ tại đúng game đó mới được rút.
- Tiền nạp và bonus nạp vẫn được cược ở bất kỳ game nào.
- Withdrawal hiển thị tổng số còn thiếu và chi tiết theo từng game.

Xem `HUONG_DAN_TEST_HOAN_TRA_THEO_GAME_KHONG_DOI_DB.txt` để test đầy đủ.
