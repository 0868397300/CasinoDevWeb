USE [CasinoSimPlatform_Core];
GO

/* ============================================================
   DEPOSIT ORDER STATUS DETAIL PATCH
   - Không xóa dữ liệu cũ.
   - Chuẩn hóa 4 trạng thái: PENDING, SUCCESS, FAILED, EXPIRED.
   - completed_at là thời điểm kết thúc của SUCCESS/FAILED/EXPIRED.
   - selected_promotion_id giữ chương trình người chơi đã chọn lúc tạo đơn.
   ============================================================ */

IF OBJECT_ID(N'[payment].[deposit_orders]', N'U') IS NULL
BEGIN
    THROW 50001, N'Không tìm thấy bảng payment.deposit_orders.', 1;
END;
GO

IF COL_LENGTH(N'payment.deposit_orders', N'completed_at') IS NULL
BEGIN
    ALTER TABLE [payment].[deposit_orders]
        ADD [completed_at] datetime2(3) NULL;
END;
GO

IF COL_LENGTH(N'payment.deposit_orders', N'selected_promotion_id') IS NULL
BEGIN
    ALTER TABLE [payment].[deposit_orders]
        ADD [selected_promotion_id] bigint NULL;
END;
GO

/* Mở rộng CHECK trạng thái để website có thể hiển thị đơn hết hạn. */
IF EXISTS (
    SELECT 1
    FROM sys.check_constraints
    WHERE parent_object_id = OBJECT_ID(N'[payment].[deposit_orders]')
      AND name = N'CK_deposit_orders_status'
)
BEGIN
    ALTER TABLE [payment].[deposit_orders]
        DROP CONSTRAINT [CK_deposit_orders_status];
END;
GO

/* Dữ liệu lạ cũ được chuyển FAILED trước khi bật lại CHECK. */
UPDATE [payment].[deposit_orders]
SET [status] = N'FAILED',
    [completed_at] = COALESCE([completed_at], [pay_date], SYSDATETIME())
WHERE [status] NOT IN (N'PENDING', N'SUCCESS', N'FAILED', N'EXPIRED');
GO

ALTER TABLE [payment].[deposit_orders] WITH CHECK
ADD CONSTRAINT [CK_deposit_orders_status]
CHECK ([status] IN (N'PENDING', N'SUCCESS', N'FAILED', N'EXPIRED'));
GO

ALTER TABLE [payment].[deposit_orders]
CHECK CONSTRAINT [CK_deposit_orders_status];
GO

/* Bổ sung thời điểm kết thúc cho dữ liệu terminal cũ còn trống. */
UPDATE [payment].[deposit_orders]
SET [completed_at] = COALESCE([pay_date], [created_at], SYSDATETIME())
WHERE [status] IN (N'SUCCESS', N'FAILED', N'EXPIRED')
  AND [completed_at] IS NULL;
GO

/* Đóng các đơn chờ quá 15 phút. Logic này cũng được tự chạy trong project. */
UPDATE [payment].[deposit_orders]
SET [status] = N'EXPIRED',
    [completed_at] = SYSDATETIME()
WHERE [status] = N'PENDING'
  AND [created_at] < DATEADD(MINUTE, -15, SYSDATETIME());
GO

/* Tạo FK khuyến mãi nếu database cũ chưa có. */
IF OBJECT_ID(N'[promo].[promotions]', N'U') IS NOT NULL
   AND NOT EXISTS (
       SELECT 1
       FROM sys.foreign_keys
       WHERE parent_object_id = OBJECT_ID(N'[payment].[deposit_orders]')
         AND name = N'FK_deposit_orders_selected_promotion'
   )
BEGIN
    ALTER TABLE [payment].[deposit_orders] WITH CHECK
    ADD CONSTRAINT [FK_deposit_orders_selected_promotion]
        FOREIGN KEY ([selected_promotion_id])
        REFERENCES [promo].[promotions] ([id]);

    ALTER TABLE [payment].[deposit_orders]
        CHECK CONSTRAINT [FK_deposit_orders_selected_promotion];
END;
GO

/* Index phục vụ tab lịch sử nạp và bộ lọc trạng thái. */
IF NOT EXISTS (
    SELECT 1
    FROM sys.indexes
    WHERE object_id = OBJECT_ID(N'[payment].[deposit_orders]')
      AND name = N'IX_deposit_orders_user_status_created'
)
BEGIN
    CREATE NONCLUSTERED INDEX [IX_deposit_orders_user_status_created]
    ON [payment].[deposit_orders] ([user_id], [status], [created_at] DESC)
    INCLUDE ([order_code], [amount], [completed_at], [selected_promotion_id],
             [package_id], [gateway], [vnp_transaction_no], [bank_code], [pay_date]);
END;
GO

SELECT TOP (50)
       [id], [user_id], [order_code], [amount], [status],
       [created_at], [completed_at], [selected_promotion_id],
       [vnp_transaction_no], [bank_code], [pay_date]
FROM [payment].[deposit_orders]
ORDER BY [created_at] DESC, [id] DESC;
GO
