/* Recovered feature compatibility patch - safe to run repeatedly. */
USE [CasinoSimPlatform_Core];
GO

/* OTP workflow fields used by withdraw/password verification. */
IF COL_LENGTH(N'core.otp_requests', N'purpose') IS NULL
    ALTER TABLE core.otp_requests ADD purpose NVARCHAR(30) NULL;
GO
UPDATE core.otp_requests SET purpose = N'LEGACY' WHERE purpose IS NULL;
GO
ALTER TABLE core.otp_requests ALTER COLUMN purpose NVARCHAR(30) NOT NULL;
GO
IF COL_LENGTH(N'core.otp_requests', N'attempt_count') IS NULL
    ALTER TABLE core.otp_requests ADD attempt_count INT NOT NULL
        CONSTRAINT DF_otp_requests_attempt_count DEFAULT 0;
GO
IF EXISTS (SELECT 1 FROM sys.check_constraints
           WHERE name=N'CK_otp_requests_purpose'
             AND parent_object_id=OBJECT_ID(N'core.otp_requests'))
    ALTER TABLE core.otp_requests DROP CONSTRAINT CK_otp_requests_purpose;
GO
ALTER TABLE core.otp_requests WITH CHECK ADD CONSTRAINT CK_otp_requests_purpose
CHECK (purpose IN (N'WITHDRAW',N'PASSWORD',N'RESET_PASSWORD',N'LINK_BANK',N'LEGACY'));
GO

/* Idempotency marker: each successful order adds VIP points once only. */
IF NOT EXISTS (SELECT 1 FROM sys.indexes
               WHERE object_id=OBJECT_ID(N'payment.deposit_events')
                 AND name=N'UX_deposit_events_vip_points')
BEGIN
    CREATE UNIQUE INDEX UX_deposit_events_vip_points
        ON payment.deposit_events(deposit_order_id, event_type)
        WHERE event_type = N'VIP_POINTS_GRANTED';
END
GO

/* No new cashback table is required. Cashback uses History bets/bet_items,
   promo.promotion_claims and wallet.wallet_ledger_entries(type=CASHBACK). */
SELECT COL_LENGTH(N'promo.promotion_claims', N'required_wager') AS required_wager_exists,
       COL_LENGTH(N'promo.promotion_claims', N'current_wager') AS current_wager_exists,
       COL_LENGTH(N'promo.promotion_claims', N'wagering_status') AS wagering_status_exists;
GO

USE [CasinoSimPlatform_History];
GO

/* Standardize statuses used by Jewel sessions. */
IF EXISTS (SELECT 1 FROM sys.check_constraints
           WHERE name=N'CK_game_sessions_status'
             AND parent_object_id=OBJECT_ID(N'game.game_sessions'))
    ALTER TABLE game.game_sessions DROP CONSTRAINT CK_game_sessions_status;
GO
UPDATE game.game_sessions
   SET status = CASE WHEN ended_at IS NULL THEN N'STARTED' ELSE N'ENDED' END
 WHERE status NOT IN (N'STARTED',N'ENDED');
GO
ALTER TABLE game.game_sessions WITH CHECK ADD CONSTRAINT CK_game_sessions_status
CHECK (status IN (N'STARTED',N'ENDED'));
GO

SELECT name, definition
  FROM sys.check_constraints
 WHERE parent_object_id=OBJECT_ID(N'game.game_sessions')
   AND name=N'CK_game_sessions_status';
GO
