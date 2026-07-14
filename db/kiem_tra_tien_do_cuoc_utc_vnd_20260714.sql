/*
  CHỈ SELECT - KHÔNG SỬA DATABASE
  Quy đổi nghiệp vụ: 1 CHIP = 1.000 VND.
*/

/* Chạy tại CasinoSimPlatform_Core: xem thời điểm nhận hoàn trả theo giờ Việt Nam
   và thời điểm UTC tương ứng dùng để đối chiếu cược. */
SELECT TOP 30
       pc.id,
       pc.user_id,
       pc.granted_chip,
       pc.required_wager,
       pc.current_wager,
       pc.wagering_status,
       pc.ref_type,
       pc.ref_id AS game_id,
       pc.claim_at AS claim_at_vietnam,
       DATEADD(HOUR, -7, pc.claim_at) AS claim_at_utc_for_bet_check
FROM promo.promotion_claims pc
WHERE pc.ref_type = N'CASHBACK_GAME'
ORDER BY pc.id DESC;

/* Chạy tại CasinoSimPlatform_History: thay USER_ID để xem cược SETTLED. */
DECLARE @UserId BIGINT = 1;
SELECT TOP 100
       b.id,
       b.user_id,
       r.game_id,
       b.total_stake,
       b.status,
       b.placed_at AS placed_at_utc,
       DATEADD(HOUR, 7, b.placed_at) AS placed_at_vietnam,
       b.settled_at
FROM game.bets b
JOIN game.game_rounds r ON r.id = b.round_id
WHERE b.user_id = @UserId
  AND b.status = N'SETTLED'
ORDER BY b.placed_at DESC, b.id DESC;
