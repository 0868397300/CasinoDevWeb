USE CasinoSimPlatform_Core;
GO

/*
  Hỗ trợ luồng nạp mobile:
  - amount/status/selected_promotion_id đã nằm trong payment.deposit_orders.
  - Bổ sung index cho truy vấn tìm đơn PENDING chống tạo trùng và tải trạng thái gần nhất.
  Script an toàn để chạy nhiều lần.
*/

IF COL_LENGTH('payment.deposit_orders', 'amount') IS NULL
    THROW 51000, N'Thiếu payment.deposit_orders.amount.', 1;
GO

IF COL_LENGTH('payment.deposit_orders', 'status') IS NULL
    THROW 51000, N'Thiếu payment.deposit_orders.status.', 1;
GO

IF COL_LENGTH('payment.deposit_orders', 'selected_promotion_id') IS NULL
    THROW 51000, N'Thiếu payment.deposit_orders.selected_promotion_id.', 1;
GO

IF NOT EXISTS (
    SELECT 1
    FROM sys.indexes
    WHERE object_id = OBJECT_ID(N'payment.deposit_orders')
      AND name = N'IX_deposit_orders_user_status_created'
)
BEGIN
    CREATE NONCLUSTERED INDEX IX_deposit_orders_user_status_created
        ON payment.deposit_orders(user_id, status, created_at DESC)
        INCLUDE (amount, package_id, selected_promotion_id, order_code, gateway, completed_at);
END;
GO

IF NOT EXISTS (
    SELECT 1
    FROM sys.check_constraints
    WHERE parent_object_id = OBJECT_ID(N'payment.deposit_orders')
      AND name = N'CK_deposit_orders_status'
)
BEGIN
    ALTER TABLE payment.deposit_orders WITH CHECK
    ADD CONSTRAINT CK_deposit_orders_status
        CHECK (status IN (N'PENDING', N'PROCESSING', N'SUCCESS', N'COMPLETED', N'FAILED', N'CANCELLED', N'EXPIRED'));
END;
GO
