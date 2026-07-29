package sopvn.demo.mobile.gameplay;

import jakarta.persistence.EntityManager;
import jakarta.persistence.NoResultException;
import jakarta.persistence.PersistenceContext;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import sopvn.demo.mobile.auth.MobileAuthException;
import sopvn.demo.mobile.auth.MobileAuthService;
import sopvn.demo.mobile.gameplay.dto.MobileResultSettleRequest;
import sopvn.demo.mobile.gameplay.dto.MobileResultSettleResponse;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class MobileGameplayResultService {

    private final MobileAuthService mobileAuthService;
    private final TransactionTemplate historyTransactionTemplate;
    private final TransactionTemplate coreTransactionTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final SecureRandom secureRandom = new SecureRandom();

    @PersistenceContext(unitName = "core")
    private EntityManager coreEm;

    @PersistenceContext(unitName = "history")
    private EntityManager historyEm;

    public MobileGameplayResultService(
            MobileAuthService mobileAuthService,
            @Qualifier("historyTransactionManager") PlatformTransactionManager historyTransactionManager,
            @Qualifier("transactionManager") PlatformTransactionManager coreTransactionManager
    ) {
        this.mobileAuthService = mobileAuthService;
        this.historyTransactionTemplate = new TransactionTemplate(historyTransactionManager);
        this.coreTransactionTemplate = new TransactionTemplate(coreTransactionManager);
    }

    public MobileResultSettleResponse settleResult(
            String authorization,
            MobileResultSettleRequest request
    ) {
        if (request == null) {
            throw new MobileGameplayException(422, "Result processing data is missing.");
        }

        MobileAuthService.AccessClaims claims = validateAccessToken(authorization);
        long userId = claims.userId();

        Long betId = request.betId();
        if (betId == null || betId <= 0) {
            throw new MobileGameplayException(422, "The betId is missing.");
        }

        return historyTransactionTemplate.execute(status ->
                settleInsideHistoryTransaction(userId, request)
        );
    }

    private MobileResultSettleResponse settleInsideHistoryTransaction(
            long userId,
            MobileResultSettleRequest request
    ) {
        BetRow bet = findBet(request.betId(), userId);
        if (bet == null) {
            throw new MobileGameplayException(404, "The bet was not found.");
        }

        ExistingResultRow existingResult = findExistingResult(bet.roundId(), bet.betId());
        if (existingResult != null) {
            WalletRow wallet = coreTransactionTemplate.execute(status -> findWallet(userId));
            return toDuplicateResponse(bet, existingResult, wallet);
        }

        if (!"PLACED".equalsIgnoreCase(nullToEmpty(bet.betStatus()))) {
            throw new MobileGameplayException(409, "The bet is no longer in the PLACED state.");
        }

        if (!"BETTING".equalsIgnoreCase(nullToEmpty(bet.roundStatus()))) {
            throw new MobileGameplayException(409, "The round is no longer accepting result processing.");
        }

        String requestedOutcome = request.normalizedOutcome();

        final String outcome = requestedOutcome == null
                ? (secureRandom.nextBoolean() ? "WIN" : "LOSE")
                : requestedOutcome;

        final BigDecimal multiplier = request.normalizedMultiplier();
        final long stake = bet.totalStake();

        final long payoutAmount;
        final long walletDelta;

        if ("WIN".equals(outcome)) {
            payoutAmount = BigDecimal.valueOf(stake)
                    .multiply(multiplier)
                    .setScale(0, RoundingMode.DOWN)
                    .longValue();
            walletDelta = payoutAmount;
        } else {
            payoutAmount = 0L;
            walletDelta = -stake;
        }

        WalletLedgerResult walletLedgerResult = coreTransactionTemplate.execute(status ->
                updateWalletAndWriteLedger(
                        userId,
                        bet.betId(),
                        stake,
                        payoutAmount,
                        walletDelta,
                        outcome
                )
        );

        if (walletLedgerResult == null) {
            throw new MobileGameplayException(500, "Unable to update the wallet.");
        }

        String resultJson = buildResultJson(
                bet,
                outcome,
                stake,
                payoutAmount,
                walletDelta,
                multiplier,
                walletLedgerResult.balanceBefore(),
                walletLedgerResult.balanceAfter()
        );

        String resultHash = sha256Base64Url(resultJson + "|" + System.nanoTime());
        String rngSeed = buildRngSeed(outcome);

        Long resultId = insertGameResult(
                bet.roundId(),
                resultHash,
                rngSeed
        );

        updateBetItems(
                bet.betId(),
                payoutAmount,
                "WIN".equals(outcome) ? "WIN" : "LOSE"
        );

        updateBet(bet.betId());
        updateRound(bet.roundId(), resultJson);

        return new MobileResultSettleResponse(
                resultId,
                bet.betId(),
                bet.roundId(),
                userId,
                stake,
                payoutAmount,
                walletDelta,
                outcome,
                "SETTLED",
                "SETTLED",
                resultJson,
                resultHash,
                toIso(LocalDateTime.now(ZoneOffset.UTC)),
                new MobileResultSettleResponse.WalletSnapshot(
                        walletLedgerResult.walletId(),
                        walletLedgerResult.currencyCode(),
                        walletLedgerResult.balanceAfter(),
                        walletLedgerResult.heldBalance(),
                        walletLedgerResult.balanceBefore(),
                        walletLedgerResult.balanceAfter()
                ),
                new MobileResultSettleResponse.LedgerSnapshot(
                        walletLedgerResult.ledgerId(),
                        walletLedgerResult.ledgerType(),
                        walletLedgerResult.direction(),
                        walletLedgerResult.ledgerAmount(),
                        "BET",
                        bet.betId()
                ),
                false
        );
    }

    private MobileAuthService.AccessClaims validateAccessToken(String authorization) {
        try {
            return mobileAuthService.validateAccessToken(authorization);
        } catch (MobileAuthException ex) {
            throw new MobileGameplayException(ex.getStatusCode(), ex.getMessage());
        }
    }

    private BetRow findBet(Long betId, long userId) {
        try {
            Object[] row = (Object[]) historyEm.createNativeQuery("""
                    SELECT TOP (1)
                           b.id,
                           b.round_id,
                           b.user_id,
                           b.total_stake,
                           b.status,
                           b.placed_at,
                           gr.game_id,
                           gr.room_id,
                           gr.status AS round_status
                    FROM game.bets b
                    JOIN game.game_rounds gr ON gr.id = b.round_id
                    WHERE b.id = ?
                      AND b.user_id = ?
                    """)
                    .setParameter(1, betId)
                    .setParameter(2, userId)
                    .getSingleResult();

            return new BetRow(
                    toLong(row[0]),
                    toLong(row[1]),
                    toLong(row[2]),
                    toLong(row[3]),
                    toStringValue(row[4]),
                    toLocalDateTime(row[5]),
                    toLong(row[6]),
                    toLong(row[7]),
                    toStringValue(row[8])
            );
        } catch (NoResultException ex) {
            return null;
        }
    }

    private ExistingResultRow findExistingResult(Long roundId, Long betId) {
        try {
            Object[] row = (Object[]) historyEm.createNativeQuery("""
                    SELECT TOP (1)
                           r.id,
                           r.round_id,
                           gr.outcome_json,
                           ISNULL((
                               SELECT SUM(bi.payout)
                               FROM game.bet_items bi
                               WHERE bi.bet_id = ?
                           ), 0) AS payout_amount,
                           r.result_hash,
                           r.rng_seed,
                           r.created_at
                    FROM game.game_results r
                    JOIN game.game_rounds gr ON gr.id = r.round_id
                    WHERE r.round_id = ?
                    ORDER BY r.id DESC
                    """)
                    .setParameter(1, betId)
                    .setParameter(2, roundId)
                    .getSingleResult();

            return new ExistingResultRow(
                    toLong(row[0]),
                    toLong(row[1]),
                    toStringValue(row[2]),
                    toLong(row[3]),
                    toStringValue(row[4]),
                    toStringValue(row[5]),
                    toLocalDateTime(row[6])
            );
        } catch (NoResultException ex) {
            return null;
        }
    }

    private WalletLedgerResult updateWalletAndWriteLedger(
            long userId,
            long betId,
            long stake,
            long payoutAmount,
            long walletDelta,
            String outcome
    ) {
        WalletRow wallet = findWallet(userId);
        if (wallet == null) {
            throw new MobileGameplayException(409, "The account does not have a CHIP wallet.");
        }

        long balanceBefore = wallet.availableBalance();

        if (walletDelta < 0 && balanceBefore < Math.abs(walletDelta)) {
            throw new MobileGameplayException(409, "The balance is insufficient to process the losing result.");
        }

        long balanceAfter = balanceBefore + walletDelta;

        coreEm.createNativeQuery("""
                UPDATE wallet.wallets
                SET available_balance = ?,
                    updated_at = SYSUTCDATETIME()
                WHERE id = ?
                """)
                .setParameter(1, balanceAfter)
                .setParameter(2, wallet.id())
                .executeUpdate();

        String direction = walletDelta >= 0 ? "CREDIT" : "DEBIT";
        long ledgerAmount = Math.abs(walletDelta);

        String ledgerType = "WIN".equals(outcome)
                ? "GAME_WIN"
                : "GAME_LOSS";

        Long ledgerId = insertLedger(
                wallet.id(),
                userId,
                ledgerType,
                direction,
                ledgerAmount,
                balanceBefore,
                balanceAfter,
                "BET",
                betId
        );

        return new WalletLedgerResult(
                wallet.id(),
                wallet.currencyCode(),
                balanceBefore,
                balanceAfter,
                wallet.heldBalance(),
                ledgerId,
                ledgerType,
                direction,
                ledgerAmount
        );
    }

    private WalletRow findWallet(long userId) {
        try {
            Object[] row = (Object[]) coreEm.createNativeQuery("""
                    SELECT TOP (1)
                           id, currency_code, available_balance, held_balance
                    FROM wallet.wallets
                    WHERE user_id = ?
                      AND currency_code = N'CHIP'
                    ORDER BY id ASC
                    """)
                    .setParameter(1, userId)
                    .getSingleResult();

            return new WalletRow(
                    toLong(row[0]),
                    toStringValue(row[1]),
                    toLong(row[2]),
                    toLong(row[3])
            );
        } catch (NoResultException ex) {
            return null;
        }
    }

    private Long insertLedger(
            long walletId,
            long userId,
            String type,
            String direction,
            long amount,
            long balanceBefore,
            long balanceAfter,
            String refType,
            long refId
    ) {
        StringBuilder columns = new StringBuilder();
        StringBuilder values = new StringBuilder();

        int index = 1;
        Map<Integer, Object> params = new LinkedHashMap<>();

        if (columnExists("wallet", "wallet_ledger_entries", "wallet_id")) {
            appendColumn(columns, values, "wallet_id", "?", false);
            params.put(index++, walletId);
        }

        if (columnExists("wallet", "wallet_ledger_entries", "user_id")) {
            appendColumn(columns, values, "user_id", "?", columns.length() > 0);
            params.put(index++, userId);
        }

        appendColumn(columns, values, "type", "?", columns.length() > 0);
        params.put(index++, type);

        appendColumn(columns, values, "direction", "?", columns.length() > 0);
        params.put(index++, direction);

        appendColumn(columns, values, "amount", "?", columns.length() > 0);
        params.put(index++, amount);

        if (columnExists("wallet", "wallet_ledger_entries", "balance_before")) {
            appendColumn(columns, values, "balance_before", "?", columns.length() > 0);
            params.put(index++, balanceBefore);
        }

        if (columnExists("wallet", "wallet_ledger_entries", "balance_after")) {
            appendColumn(columns, values, "balance_after", "?", columns.length() > 0);
            params.put(index++, balanceAfter);
        }

        if (columnExists("wallet", "wallet_ledger_entries", "ref_type")) {
            appendColumn(columns, values, "ref_type", "?", columns.length() > 0);
            params.put(index++, refType);
        }

        if (columnExists("wallet", "wallet_ledger_entries", "ref_id")) {
            appendColumn(columns, values, "ref_id", "?", columns.length() > 0);
            params.put(index++, refId);
        }

        if (columnExists("wallet", "wallet_ledger_entries", "idempotency_key")) {
            appendColumn(columns, values, "idempotency_key", "?", columns.length() > 0);
            params.put(index++, "MOBILE_RESULT_" + refType + "_" + refId + "_" + direction);
        }

        if (columnExists("wallet", "wallet_ledger_entries", "description")) {
            appendColumn(columns, values, "description", "?", columns.length() > 0);
            params.put(index++, "Gameplay mobile " + direction + " betId=" + refId);
        }

        if (columnExists("wallet", "wallet_ledger_entries", "created_at")) {
            appendColumn(columns, values, "created_at", "SYSUTCDATETIME()", columns.length() > 0);
        }

        String sql = "INSERT INTO wallet.wallet_ledger_entries (" +
                columns +
                ") OUTPUT INSERTED.id VALUES (" +
                values +
                ")";

        var query = coreEm.createNativeQuery(sql);
        for (Map.Entry<Integer, Object> entry : params.entrySet()) {
            query.setParameter(entry.getKey(), entry.getValue());
        }

        Object value = query.getSingleResult();
        return toLong(value);
    }

    private void appendColumn(
            StringBuilder columns,
            StringBuilder values,
            String column,
            String value,
            boolean comma
    ) {
        if (comma) {
            columns.append(", ");
            values.append(", ");
        }

        columns.append(column);
        values.append(value);
    }

    private boolean columnExists(String schema, String table, String column) {
        Object value = coreEm.createNativeQuery("""
                SELECT COUNT(1)
                FROM INFORMATION_SCHEMA.COLUMNS
                WHERE TABLE_SCHEMA = ?
                  AND TABLE_NAME = ?
                  AND COLUMN_NAME = ?
                """)
                .setParameter(1, schema)
                .setParameter(2, table)
                .setParameter(3, column)
                .getSingleResult();

        Long count = toLong(value);
        return count != null && count > 0;
    }

    private Long insertGameResult(
            Long roundId,
            String resultHash,
            String rngSeed
    ) {
        Object value = historyEm.createNativeQuery("""
                INSERT INTO game.game_results(round_id, result_hash, rng_seed, created_at)
                OUTPUT INSERTED.id
                VALUES (?, ?, ?, SYSUTCDATETIME())
                """)
                .setParameter(1, roundId)
                .setParameter(2, resultHash)
                .setParameter(3, rngSeed)
                .getSingleResult();

        return toLong(value);
    }

    private void updateBetItems(Long betId, Long payoutAmount, String resultStatus) {
        historyEm.createNativeQuery("""
                UPDATE game.bet_items
                SET payout = ?,
                    result_status = ?
                WHERE bet_id = ?
                """)
                .setParameter(1, payoutAmount)
                .setParameter(2, resultStatus)
                .setParameter(3, betId)
                .executeUpdate();
    }

    private void updateBet(Long betId) {
        historyEm.createNativeQuery("""
                UPDATE game.bets
                SET status = N'SETTLED',
                    settled_at = SYSUTCDATETIME()
                WHERE id = ?
                """)
                .setParameter(1, betId)
                .executeUpdate();
    }

    private void updateRound(Long roundId, String resultJson) {
        historyEm.createNativeQuery("""
                UPDATE game.game_rounds
                SET status = N'SETTLED',
                    outcome_json = ?,
                    settled_at = SYSUTCDATETIME()
                WHERE id = ?
                """)
                .setParameter(1, resultJson)
                .setParameter(2, roundId)
                .executeUpdate();
    }

    private String buildResultJson(
            BetRow bet,
            String outcome,
            long stake,
            long payoutAmount,
            long walletDelta,
            BigDecimal multiplier,
            long balanceBefore,
            long balanceAfter
    ) {
        try {
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("betId", bet.betId());
            data.put("roundId", bet.roundId());
            data.put("gameId", bet.gameId());
            data.put("roomId", bet.roomId());
            data.put("outcome", outcome);
            data.put("stake", stake);
            data.put("multiplier", multiplier);
            data.put("payoutAmount", payoutAmount);
            data.put("walletDelta", walletDelta);
            data.put("balanceBefore", balanceBefore);
            data.put("balanceAfter", balanceAfter);
            data.put("source", "MOBILE_GAMEPLAY_CORE_TASK_3");

            return objectMapper.writeValueAsString(data);
        } catch (Exception ex) {
            return "{\"outcome\":\"" + outcome + "\",\"payoutAmount\":" + payoutAmount + "}";
        }
    }

    private MobileResultSettleResponse toDuplicateResponse(
            BetRow bet,
            ExistingResultRow existingResult,
            WalletRow wallet
    ) {
        String outcome = extractOutcome(existingResult.resultJson());
        long payoutAmount = existingResult.payoutAmount() == null ? 0L : existingResult.payoutAmount();

        return new MobileResultSettleResponse(
                existingResult.resultId(),
                bet.betId(),
                bet.roundId(),
                bet.userId(),
                bet.totalStake(),
                payoutAmount,
                0L,
                outcome,
                bet.betStatus(),
                bet.roundStatus(),
                existingResult.resultJson(),
                existingResult.resultHash(),
                toIso(existingResult.createdAt()),
                wallet == null ? null : new MobileResultSettleResponse.WalletSnapshot(
                        wallet.id(),
                        wallet.currencyCode(),
                        wallet.availableBalance(),
                        wallet.heldBalance(),
                        wallet.availableBalance(),
                        wallet.availableBalance()
                ),
                null,
                true
        );
    }

    private String extractOutcome(String resultJson) {
        if (resultJson == null || resultJson.isBlank()) {
            return "SETTLED";
        }

        if (resultJson.contains("\"WIN\"")) {
            return "WIN";
        }

        if (resultJson.contains("\"LOSE\"")) {
            return "LOSE";
        }

        return "SETTLED";
    }

    private String buildRngSeed(String outcome) {
        return ("MOBILE_TASK_3_" + outcome + "_" + System.nanoTime());
    }

    private String sha256Base64Url(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        } catch (Exception ex) {
            return "hash-error-" + System.nanoTime();
        }
    }

    private Long toLong(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        return Long.parseLong(value.toString());
    }

    private String toStringValue(Object value) {
        return value == null ? null : value.toString();
    }

    private LocalDateTime toLocalDateTime(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof LocalDateTime localDateTime) {
            return localDateTime;
        }
        if (value instanceof java.sql.Timestamp timestamp) {
            return timestamp.toLocalDateTime();
        }
        return LocalDateTime.parse(value.toString());
    }

    private String toIso(LocalDateTime value) {
        if (value == null) {
            return null;
        }
        return OffsetDateTime.of(value, ZoneOffset.UTC).toString();
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private record BetRow(
            Long betId,
            Long roundId,
            Long userId,
            Long totalStake,
            String betStatus,
            LocalDateTime placedAt,
            Long gameId,
            Long roomId,
            String roundStatus
    ) {}

    private record ExistingResultRow(
            Long resultId,
            Long roundId,
            String resultJson,
            Long payoutAmount,
            String resultHash,
            String rngSeed,
            LocalDateTime createdAt
    ) {}

    private record WalletRow(
            Long id,
            String currencyCode,
            Long availableBalance,
            Long heldBalance
    ) {}

    private record WalletLedgerResult(
            Long walletId,
            String currencyCode,
            Long balanceBefore,
            Long balanceAfter,
            Long heldBalance,
            Long ledgerId,
            String ledgerType,
            String direction,
            Long ledgerAmount
    ) {}
}