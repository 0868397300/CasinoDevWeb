USE [CasinoSimPlatform_Core];
GO

IF EXISTS (
    SELECT 1
    FROM sys.check_constraints
    WHERE name = N'CK_deposit_orders_status'
      AND parent_object_id = OBJECT_ID(N'payment.deposit_orders')
)
BEGIN
    ALTER TABLE payment.deposit_orders DROP CONSTRAINT CK_deposit_orders_status;
END
GO

ALTER TABLE payment.deposit_orders
ADD CONSTRAINT CK_deposit_orders_status
CHECK (status IN (N'PENDING', N'PROCESSING', N'SUCCESS', N'COMPLETED', N'FAILED', N'CANCELLED', N'EXPIRED'));
GO
