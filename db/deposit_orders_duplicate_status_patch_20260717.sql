USE CasinoSimPlatform_Core;
GO

/*
  payment.deposit_orders đã có đủ các cột nghiệp vụ:
  - amount
  - status
  - selected_promotion_id

  Chức năng chống tạo đơn trùng được xử lý bằng khóa user ở backend và tái sử dụng
  đơn PENDING còn hạn. Index dưới đây chỉ tối ưu truy vấn kiểm tra đơn đang xử lý;
  không thêm cột và không làm thay đổi dữ liệu hiện có.
*/
IF OBJECT_ID(N'payment.deposit_orders', N'U') IS NOT NULL
   AND NOT EXISTS (
       SELECT 1
       FROM sys.indexes
       WHERE object_id = OBJECT_ID(N'payment.deposit_orders')
         AND name = N'IX_deposit_orders_user_status_created'
   )
BEGIN
    CREATE NONCLUSTERED INDEX [IX_deposit_orders_user_status_created]
        ON [payment].[deposit_orders] ([user_id], [status], [created_at] DESC)
        INCLUDE ([package_id], [selected_promotion_id], [amount], [order_code], [gateway], [completed_at]);
END
GO

SELECT TOP (20)
       id,
       user_id,
       package_id,
       amount,
       status,
       selected_promotion_id,
       order_code,
       created_at,
       completed_at
FROM payment.deposit_orders
ORDER BY created_at DESC, id DESC;
GO
