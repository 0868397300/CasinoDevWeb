USE [CasinoSimPlatform_Core];
GO

SET XACT_ABORT ON;
GO

BEGIN TRY
    BEGIN TRANSACTION;

    IF NOT EXISTS (
        SELECT 1
        FROM payment.withdraw_channels
        WHERE code = N'BANK'
    )
    BEGIN
        INSERT INTO payment.withdraw_channels(code, name, is_active)
        VALUES (N'BANK', N'Ngân hàng', 1);
    END
    ELSE
    BEGIN
        UPDATE payment.withdraw_channels
        SET is_active = 1
        WHERE code = N'BANK';
    END;

    IF NOT EXISTS (
        SELECT 1
        FROM sys.indexes
        WHERE object_id = OBJECT_ID(N'payment.withdraw_requests')
          AND name = N'IX_withdraw_requests_mobile_history'
    )
    BEGIN
        CREATE NONCLUSTERED INDEX IX_withdraw_requests_mobile_history
            ON payment.withdraw_requests(user_id ASC, created_at DESC)
            INCLUDE (status, amount_chip, decided_at, bank_code, bank_name,
                     bank_account_no, bank_account_name);
    END;

    COMMIT TRANSACTION;
END TRY
BEGIN CATCH
    IF @@TRANCOUNT > 0 ROLLBACK TRANSACTION;
    THROW;
END CATCH;
GO

SELECT code, name, is_active
FROM payment.withdraw_channels
WHERE code = N'BANK';

SELECT name, type_desc
FROM sys.indexes
WHERE object_id = OBJECT_ID(N'payment.withdraw_requests')
  AND name = N'IX_withdraw_requests_mobile_history';
GO
