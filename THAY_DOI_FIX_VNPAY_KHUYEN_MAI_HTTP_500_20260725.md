# Fix VNPAY có khuyến mãi bị HTTP 500

## Luồng mới

1. Callback VNPAY xác thực chữ ký, mã đơn và số tiền.
2. Transaction chính khóa `deposit_orders` và `wallets`, ghi đúng một ledger `DEPOSIT`, cập nhật đơn thành `SUCCESS`, rồi commit.
3. Sau commit, event `DepositSucceededEvent` mở transaction độc lập để ghi ledger `BONUS` và `promotion_claims`.
4. Lỗi riêng của khuyến mãi được ghi thành event `PROMOTION_APPLY_FAILED`; không rollback CHIP nạp gốc và không làm trang return trả HTTP 500.
5. Callback lặp lại và admin reconciliation đều idempotent; admin và callback khóa chung dòng đơn để tránh cộng trùng.

## File thay đổi

- `src/main/java/sopvn/demo/payment/controller/VnPayController.java`
- `src/main/java/sopvn/demo/payment/service/ClientDepositService.java`
- `src/main/java/sopvn/demo/payment/service/AdminPaymentService.java`
- `src/main/java/sopvn/demo/payment/service/DepositPromotionSettlementService.java`
- `src/main/java/sopvn/demo/payment/event/DepositSucceededEvent.java`
- `src/main/java/sopvn/demo/payment/event/DepositSucceededListener.java`
- `src/main/java/sopvn/demo/payment/repository/DepositOrderRepository.java`
- `src/main/java/sopvn/demo/promo/service/PromotionRewardService.java`
- `db/FIX_VNPAY_PROMOTION_CALLBACK_500_20260725.sql`

## Database bắt buộc

Chạy `FIX_VNPAY_PROMOTION_CALLBACK_500_20260725.sql` trên `CasinoSimPlatform_Core` trước khi test.
