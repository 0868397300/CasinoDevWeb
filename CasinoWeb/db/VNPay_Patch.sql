USE CasinoSimPlatform_Core;
GO

/* ============================================================
   VNPAY SANDBOX DEPOSIT PATCH 2026-03-13
   - Cho phép đơn nạp lưu promo người chơi đã chọn
   - Lưu thêm bank_code / vnp_transaction_no / pay_date
   - Seed cấu hình VNPAY sandbox
   ============================================================ */

IF COL_LENGTH('payment.deposit_orders','selected_promotion_id') IS NULL
    ALTER TABLE payment.deposit_orders ADD selected_promotion_id bigint NULL;
GO

IF COL_LENGTH('payment.deposit_orders','vnp_transaction_no') IS NULL
    ALTER TABLE payment.deposit_orders ADD vnp_transaction_no nvarchar(50) NULL;
GO

IF COL_LENGTH('payment.deposit_orders','bank_code') IS NULL
    ALTER TABLE payment.deposit_orders ADD bank_code nvarchar(30) NULL;
GO

IF COL_LENGTH('payment.deposit_orders','pay_date') IS NULL
    ALTER TABLE payment.deposit_orders ADD pay_date nvarchar(14) NULL;
GO

IF NOT EXISTS (
    SELECT 1
    FROM sys.foreign_keys
    WHERE name = N'FK_deposit_orders_selected_promotion'
)
BEGIN
    ALTER TABLE payment.deposit_orders
      ADD CONSTRAINT FK_deposit_orders_selected_promotion
      FOREIGN KEY(selected_promotion_id) REFERENCES promo.promotions(id);
END
GO

IF EXISTS (
    SELECT 1
    FROM payment.payment_gateway_configs
    WHERE gateway = N'VNPAY' AND mode = N'SANDBOX'
)
BEGIN
    UPDATE payment.payment_gateway_configs
       SET merchant_code = N'DGU6D1QC',
           secret = N'V94O4DGBQAOU1V3O6YXAK41Z5ZS7G7MJ',
           return_url = N'http://localhost:8080/payment/vnpay/return',
           ipn_url = N'http://localhost:8080/payment/vnpay/ipn'
     WHERE gateway = N'VNPAY' AND mode = N'SANDBOX';
END
ELSE
BEGIN
    INSERT INTO payment.payment_gateway_configs(gateway, mode, merchant_code, secret, return_url, ipn_url)
    VALUES (N'VNPAY', N'SANDBOX', N'DGU6D1QC', N'V94O4DGBQAOU1V3O6YXAK41Z5ZS7G7MJ',
            N'http://localhost:8080/payment/vnpay/return',
            N'http://localhost:8080/payment/vnpay/ipn');
END
GO

SELECT TOP 20
    id, order_code, amount, status, selected_promotion_id, vnp_transaction_no, bank_code, pay_date
FROM payment.deposit_orders
ORDER BY id DESC;
GO

SELECT gateway, mode, merchant_code, return_url, ipn_url
FROM payment.payment_gateway_configs
WHERE gateway = N'VNPAY' AND mode = N'SANDBOX';
GO
