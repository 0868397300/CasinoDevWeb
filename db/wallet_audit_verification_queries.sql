USE CasinoSimPlatform_Core;
GO

/* ============================================================
   FILE KIỂM TRA 3 TÍNH NĂNG VÍ - CHỈ SELECT, KHÔNG SỬA DATABASE
   ============================================================ */

/* 1. Kiểm tra khoản tiền bị giữ và nguồn lý do */
SELECT TOP 100
       h.id AS hold_id,
       h.wallet_id,
       h.hold_type,
       h.amount,
       h.status AS hold_status,
       h.ref_type,
       h.ref_id,
       h.created_at,
       h.released_at,
       wr.status AS withdraw_status,
       wr.note AS withdraw_note,
       wr.bank_name,
       RIGHT(wr.bank_account_no, 4) AS bank_account_last4,
       aa.action_type AS admin_action_type,
       aa.reason AS admin_reason
FROM wallet.wallet_holds h
LEFT JOIN payment.withdraw_requests wr
       ON h.ref_type = N'WITHDRAW_REQUEST'
      AND wr.id = h.ref_id
LEFT JOIN admin.admin_actions aa
       ON h.ref_type = N'ADMIN_ACTION'
      AND aa.id = h.ref_id
ORDER BY h.id DESC;
GO

/* 2. Kiểm tra lịch sử biến động ví */
SELECT TOP 200
       le.id,
       le.wallet_id,
       le.type,
       le.direction,
       le.amount,
       le.ref_type,
       le.ref_id,
       le.idempotency_key,
       le.created_at,
       CASE
           WHEN le.direction = N'CREDIT' THEN le.amount
           ELSE -le.amount
       END AS signed_available_change
FROM wallet.wallet_ledger_entries le
ORDER BY le.id DESC;
GO

/* 3. Tổng ledger hiện tại phải khớp available_balance */
SELECT w.id AS wallet_id,
       w.user_id,
       w.available_balance,
       COALESCE(SUM(CASE WHEN le.direction = N'CREDIT' THEN le.amount ELSE -le.amount END), 0) AS ledger_available,
       w.available_balance
         - COALESCE(SUM(CASE WHEN le.direction = N'CREDIT' THEN le.amount ELSE -le.amount END), 0) AS available_difference
FROM wallet.wallets w
LEFT JOIN wallet.wallet_ledger_entries le ON le.wallet_id = w.id
GROUP BY w.id, w.user_id, w.available_balance
ORDER BY ABS(w.available_balance
         - COALESCE(SUM(CASE WHEN le.direction = N'CREDIT' THEN le.amount ELSE -le.amount END), 0)) DESC,
         w.id DESC;
GO

/* 4. held_balance hiện tại phải khớp tổng hold trạng thái HELD */
SELECT w.id AS wallet_id,
       w.user_id,
       w.held_balance,
       COALESCE(SUM(CASE WHEN h.status = N'HELD' THEN h.amount ELSE 0 END), 0) AS active_hold_sum,
       w.held_balance
         - COALESCE(SUM(CASE WHEN h.status = N'HELD' THEN h.amount ELSE 0 END), 0) AS held_difference
FROM wallet.wallets w
LEFT JOIN wallet.wallet_holds h ON h.wallet_id = w.id
GROUP BY w.id, w.user_id, w.held_balance
ORDER BY ABS(w.held_balance
         - COALESCE(SUM(CASE WHEN h.status = N'HELD' THEN h.amount ELSE 0 END), 0)) DESC,
         w.id DESC;
GO

/* 5. Snapshot mới nhất */
WITH latest_snapshot AS (
    SELECT s.*,
           ROW_NUMBER() OVER (PARTITION BY s.wallet_id ORDER BY s.created_at DESC, s.id DESC) AS rn
    FROM wallet.balance_snapshots s
)
SELECT s.id,
       s.wallet_id,
       s.as_of_date,
       s.created_at,
       s.available_balance,
       s.held_balance
FROM latest_snapshot s
WHERE s.rn = 1
ORDER BY s.id DESC;
GO
