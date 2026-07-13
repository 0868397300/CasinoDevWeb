# Wallet Holds, Ledger Details & Balance Snapshot Reconciliation

## Database
Không thêm bảng/cột. Schema hiện tại đã đủ:
- `wallet.wallet_holds`
- `wallet.wallet_ledger_entries`
- `wallet.balance_snapshots`
- `admin.admin_actions`
- `payment.withdraw_requests`
- `payment.deposit_orders`

## Thay đổi chính
- Hold DTO được làm giàu lý do từ bản ghi tham chiếu.
- Ledger DTO có nhãn, mô tả nghiệp vụ, tham chiếu và link kiểm tra.
- Admin search được hold/deposit/withdraw bằng ID tham chiếu.
- Snapshot đối soát đúng tại thời điểm chụp:
  - `available_balance` so với net ledger.
  - `held_balance` so với các hold còn hiệu lực.
- Excel export chứa các cột chi tiết mới.

Xem `HUONG_DAN_TEST_3_TINH_NANG_VI_CHI_TIET.txt`.
