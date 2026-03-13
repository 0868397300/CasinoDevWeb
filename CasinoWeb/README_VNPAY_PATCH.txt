Bản ZIP này được tạo bằng cách lấy project gốc casinowed.zip rồi chép đè patch VNPAY sandbox vào.

Các file chính đã thêm/sửa:
- src/main/java/sopvn/demo/payment/controller/VnPayController.java
- src/main/java/sopvn/demo/payment/service/ClientDepositService.java
- src/main/java/sopvn/demo/payment/service/VnPaySupport.java
- src/main/java/sopvn/demo/payment/entity/DepositOrderEntity.java
- src/main/java/sopvn/demo/payment/repository/DepositEventRepository.java
- src/main/java/sopvn/demo/payment/repository/DepositOrderRepository.java
- src/main/java/sopvn/demo/payment/repository/PaymentGatewayConfigRepository.java
- src/main/java/sopvn/demo/promo/repository/PromotionRepository.java
- src/main/java/sopvn/demo/promo/service/PromotionRewardService.java
- src/main/java/sopvn/demo/wallet/repository/WalletLedgerEntryRepository.java
- src/main/java/sopvn/demo/admin/service/AdminPaymentService.java
- src/main/resources/templates/client/pages/me-center.html
- src/main/resources/templates/client/pages/payment-result.html
- src/main/resources/templates/client/layout.html
- src/main/resources/static/client/css/site.css
- db/VNPay_Sandbox_Deposit_Patch_20260313.sql

Lưu ý:
- Đây là bản đã merge file, nhưng trong môi trường hiện tại không có Maven online để build verify 100%.
- Sau khi import project, nên chạy Project Clean / mvn clean rồi chạy lại app.
