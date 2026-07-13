USE [CasinoSimPlatform_Core];
GO

/* ============================================================
   DEPOSIT ORDER STATUS DETAIL PATCH - SAFE / IDEMPOTENT

   Mục tiêu:
   - PENDING : vừa tạo, đang chờ VNPAY.
   - SUCCESS : thanh toán thành công, completed_at có dữ liệu, đã cộng CHIP.
   - FAILED  : bị hủy/từ chối/sai trạng thái, không cộng CHIP.
   - EXPIRED : quá 15 phút chưa xác nhận, không cộng CHIP.
   - Lưu selected_promotion_id ngay lúc tạo đơn.
   - Lưu mã giao dịch, ngân hàng và thời gian thanh toán VNPAY.
   - Chặn một deposit_order bị cộng CHIP gốc hai lần.

   Patch có thể chạy nhiều lần và không xóa dữ liệu nghiệp vụ.
   ============================================================ */

IF OBJECT_ID(N'[payment].[deposit_orders]', N'U') IS NULL
BEGIN
    THROW 50001, N'Không tìm thấy bảng payment.deposit_orders.', 1;
END;
GO

/* 1. Bổ sung các cột cần cho trạng thái nạp chi tiết. */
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

IF COL_LENGTH(N'payment.deposit_orders', N'vnp_transaction_no') IS NULL
BEGIN
    ALTER TABLE [payment].[deposit_orders]
        ADD [vnp_transaction_no] nvarchar(100) NULL;
END;
GO

IF COL_LENGTH(N'payment.deposit_orders', N'bank_code') IS NULL
BEGIN
    ALTER TABLE [payment].[deposit_orders]
        ADD [bank_code] nvarchar(50) NULL;
END;
GO

IF COL_LENGTH(N'payment.deposit_orders', N'pay_date') IS NULL
BEGIN
    ALTER TABLE [payment].[deposit_orders]
        ADD [pay_date] datetime2(3) NULL;
END;
GO

/* 2. Chuẩn hóa dữ liệu trạng thái cũ. */
UPDATE [payment].[deposit_orders]
SET [status] = UPPER(LTRIM(RTRIM([status])))
WHERE [status] IS NOT NULL;
GO

UPDATE [payment].[deposit_orders]
SET [status] = N'FAILED',
    [completed_at] = COALESCE([completed_at], [pay_date], [created_at], SYSDATETIME())
WHERE [status] IS NULL
   OR [status] = N''
   OR [status] NOT IN (N'PENDING', N'SUCCESS', N'FAILED', N'EXPIRED');
GO

/* 3. Gỡ các CHECK cũ có kiểm tra cột status rồi tạo lại CHECK chuẩn. */
DECLARE @DropStatusChecks nvarchar(max) = N'';
SELECT @DropStatusChecks = @DropStatusChecks
    + N'ALTER TABLE [payment].[deposit_orders] DROP CONSTRAINT '
    + QUOTENAME(cc.[name]) + N';' + CHAR(13)
FROM sys.check_constraints cc
WHERE cc.parent_object_id = OBJECT_ID(N'[payment].[deposit_orders]')
  AND LOWER(cc.[definition]) LIKE N'%status%';

IF @DropStatusChecks <> N''
    EXEC sys.sp_executesql @DropStatusChecks;
GO

ALTER TABLE [payment].[deposit_orders] WITH CHECK
ADD CONSTRAINT [CK_deposit_orders_status]
CHECK ([status] IN (N'PENDING', N'SUCCESS', N'FAILED', N'EXPIRED'));
GO

ALTER TABLE [payment].[deposit_orders]
CHECK CONSTRAINT [CK_deposit_orders_status];
GO

/* 4. completed_at phải có ở trạng thái đã kết thúc. */
UPDATE [payment].[deposit_orders]
SET [completed_at] = COALESCE([completed_at], [pay_date], [created_at], SYSDATETIME())
WHERE [status] IN (N'SUCCESS', N'FAILED', N'EXPIRED')
  AND [completed_at] IS NULL;
GO

/* Đơn PENDING cũ quá 15 phút được đóng thành EXPIRED. */
UPDATE [payment].[deposit_orders]
SET [status] = N'EXPIRED',
    [completed_at] = SYSDATETIME()
WHERE [status] = N'PENDING'
  AND [created_at] < DATEADD(MINUTE, -15, SYSDATETIME());
GO

/* 5. Khuyến mãi đã bị xóa hoặc không tồn tại thì đưa về NULL trước khi tạo FK. */
IF OBJECT_ID(N'[promo].[promotions]', N'U') IS NOT NULL
BEGIN
    UPDATE d
       SET d.[selected_promotion_id] = NULL
    FROM [payment].[deposit_orders] d
    LEFT JOIN [promo].[promotions] p ON p.[id] = d.[selected_promotion_id]
    WHERE d.[selected_promotion_id] IS NOT NULL
      AND p.[id] IS NULL;
END;
GO

IF OBJECT_ID(N'[promo].[promotions]', N'U') IS NOT NULL
   AND NOT EXISTS (
       SELECT 1
       FROM sys.foreign_keys
       WHERE parent_object_id = OBJECT_ID(N'[payment].[deposit_orders]')
         AND [name] = N'FK_deposit_orders_selected_promotion'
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

/* 6. Index phục vụ lịch sử nạp và bộ lọc admin. */
IF NOT EXISTS (
    SELECT 1
    FROM sys.indexes
    WHERE object_id = OBJECT_ID(N'[payment].[deposit_orders]')
      AND [name] = N'IX_deposit_orders_user_status_created'
)
BEGIN
    CREATE NONCLUSTERED INDEX [IX_deposit_orders_user_status_created]
    ON [payment].[deposit_orders] ([user_id], [status], [created_at] DESC)
    INCLUDE ([order_code], [amount], [completed_at], [selected_promotion_id],
             [package_id], [gateway], [vnp_transaction_no], [bank_code], [pay_date]);
END;
GO

/* 7. Lớp bảo vệ DB: một đơn nạp chỉ có một CREDIT gốc vào ví. */
IF OBJECT_ID(N'[wallet].[wallet_ledger_entries]', N'U') IS NOT NULL
   AND NOT EXISTS (
       SELECT 1
       FROM sys.indexes
       WHERE object_id = OBJECT_ID(N'[wallet].[wallet_ledger_entries]')
         AND [name] = N'UX_wallet_ledger_deposit_order_credit'
   )
BEGIN
    IF NOT EXISTS (
        SELECT [ref_id]
        FROM [wallet].[wallet_ledger_entries]
        WHERE [type] = N'DEPOSIT'
          AND [direction] = N'CREDIT'
          AND [ref_type] = N'DEPOSIT_ORDER'
        GROUP BY [ref_id]
        HAVING COUNT_BIG(*) > 1
    )
    BEGIN
        CREATE UNIQUE NONCLUSTERED INDEX [UX_wallet_ledger_deposit_order_credit]
        ON [wallet].[wallet_ledger_entries] ([ref_id])
        WHERE [type] = N'DEPOSIT'
          AND [direction] = N'CREDIT'
          AND [ref_type] = N'DEPOSIT_ORDER';
    END
    ELSE
    BEGIN
        PRINT N'CẢNH BÁO: Đang có deposit_order bị CREDIT nhiều lần. Hãy đối soát trước khi tạo unique index.';
    END
END;
GO

/* 8. Kết quả kiểm tra nhanh sau khi chạy patch. */
SELECT [status], COUNT_BIG(*) AS [total_orders]
FROM [payment].[deposit_orders]
GROUP BY [status]
ORDER BY [status];
GO

SELECT TOP (50)
       d.[id], d.[user_id], d.[order_code], d.[amount], d.[status],
       d.[created_at], d.[completed_at], d.[selected_promotion_id],
       d.[vnp_transaction_no], d.[bank_code], d.[pay_date]
FROM [payment].[deposit_orders] d
ORDER BY d.[created_at] DESC, d.[id] DESC;
GO
