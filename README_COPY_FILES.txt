CasinoWeb VNPAY patch files

Cách dùng:
1. Mở project CasinoWeb gốc của bạn.
2. Chép đè các file trong gói này vào đúng path tương ứng.
3. Chạy thêm file SQL: db/VNPay_Sandbox_Deposit_Patch_20260313.sql
4. Start project và test /me/deposit

Danh sách file trong gói:
- VNPAY_SETUP_NOTES.md
- db/VNPay_Sandbox_Deposit_Patch_20260313.sql
- src/main/java/sopvn/demo/payment/controller/VnPayController.java
- src/main/java/sopvn/demo/payment/repository/DepositEventRepository.java
- src/main/java/sopvn/demo/payment/service/ClientDepositService.java
- src/main/java/sopvn/demo/payment/service/VnPaySupport.java
- src/main/resources/templates/client/pages/payment-result.html
- src/main/java/sopvn/demo/admin/service/AdminPaymentService.java
- src/main/java/sopvn/demo/payment/entity/DepositOrderEntity.java
- src/main/java/sopvn/demo/payment/repository/DepositOrderRepository.java
- src/main/java/sopvn/demo/payment/repository/PaymentGatewayConfigRepository.java
- src/main/java/sopvn/demo/promo/repository/PromotionRepository.java
- src/main/java/sopvn/demo/promo/service/PromotionRewardService.java
- src/main/java/sopvn/demo/wallet/repository/WalletLedgerEntryRepository.java
- src/main/resources/static/client/css/site.css
- src/main/resources/templates/client/layout.html
- src/main/resources/templates/client/pages/me-center.html