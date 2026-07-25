package sopvn.demo.game.crash.service;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Lazy;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import sopvn.demo.core.service.WalletService;
import sopvn.demo.game.dto.GameInfo;
import sopvn.demo.game.dto.GameRuleOddsConfig;
import sopvn.demo.game.repository.GameJdbcRepository;
import sopvn.demo.game.repository.GameRuleConfigRepository;
import sopvn.demo.game.service.GameConfigActivationService;
import sopvn.demo.wallet.exception.InsufficientChipsException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class CrashService {

    public record PlaceBetRequest(Long roundId, long stake, BigDecimal autoCashoutMultiplier) {}
    public record PlaceBetResponse(Long roundId,
                                   Long betId,
                                   long stake,
                                   BigDecimal autoCashoutMultiplier) {}
    public record CashoutRequest(long betId) {}
    public record CashoutResponse(long roundId,
                                  long betId,
                                  BigDecimal multiplier,
                                  long cashoutAmount,
                                  boolean automatic) {}

    private static final String GAME_CODE = "CRASH_01";
    private static final String ROOM_CODE = CrashRoomLoopService.ROOM_CODE;
    private static final BigDecimal MIN_AUTO_CASHOUT = new BigDecimal("1.01");
    private static final BigDecimal DEFAULT_MAX_AUTO_CASHOUT = new BigDecimal("1000.00");

    private record CrashRoundConfig(long minBet,
                                    long maxBet,
                                    int countdownSeconds,
                                    BigDecimal maxAutoCashout,
                                    BigDecimal houseFactor,
                                    Map<String, Object> payload) {}

    private final CrashEngine crashEngine;
    private final CrashWebSocketHandler webSocketHandler;
    private final CrashRoomLoopService crashRoomLoopService;
    private final JdbcTemplate jdbcTemplate;
    private final WalletService walletService;
    private final GameJdbcRepository gameJdbcRepository;
    private final GameRuleConfigRepository gameRuleConfigRepository;
    private final GameConfigActivationService gameConfigActivationService;
    private final CrashLeaderboardRefreshService leaderboardRefreshService;
    private final TransactionTemplate crashTransaction;
    private final ObjectMapper mapper = new ObjectMapper();
    private final Map<Long, CrashRoundConfig> roundConfigs = new ConcurrentHashMap<>();

    public CrashService(CrashEngine crashEngine,
                        CrashWebSocketHandler webSocketHandler,
                        @Lazy CrashRoomLoopService crashRoomLoopService,
                        JdbcTemplate jdbcTemplate,
                        WalletService walletService,
                        GameJdbcRepository gameJdbcRepository,
                        GameRuleConfigRepository gameRuleConfigRepository,
                        GameConfigActivationService gameConfigActivationService,
                        CrashLeaderboardRefreshService leaderboardRefreshService,
                        @Qualifier("transactionManager") PlatformTransactionManager transactionManager) {
        this.crashEngine = crashEngine;
        this.webSocketHandler = webSocketHandler;
        this.crashRoomLoopService = crashRoomLoopService;
        this.jdbcTemplate = jdbcTemplate;
        this.walletService = walletService;
        this.gameJdbcRepository = gameJdbcRepository;
        this.gameRuleConfigRepository = gameRuleConfigRepository;
        this.gameConfigActivationService = gameConfigActivationService;
        this.leaderboardRefreshService = leaderboardRefreshService;
        this.crashTransaction = new TransactionTemplate(transactionManager);
        this.crashTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.crashTransaction.setTimeout(5);
    }

    @PostConstruct
    public void ensureCrashSchema() {
        jdbcTemplate.execute("""
                IF COL_LENGTH(N'CasinoSimPlatform_History.game.bets', N'auto_cashout_multiplier') IS NULL
                    ALTER TABLE [CasinoSimPlatform_History].[game].[bets]
                    ADD auto_cashout_multiplier DECIMAL(18,4) NULL;

                IF NOT EXISTS (
                    SELECT 1
                    FROM [CasinoSimPlatform_History].sys.indexes
                    WHERE name = N'UQ_crash_cashouts_bet_id'
                      AND object_id = OBJECT_ID(N'[CasinoSimPlatform_History].[game].[crash_cashouts]')
                )
                AND NOT EXISTS (
                    SELECT bet_id
                    FROM [CasinoSimPlatform_History].[game].[crash_cashouts]
                    GROUP BY bet_id
                    HAVING COUNT(1) > 1
                )
                    CREATE UNIQUE INDEX UQ_crash_cashouts_bet_id
                    ON [CasinoSimPlatform_History].[game].[crash_cashouts](bet_id);

                IF NOT EXISTS (
                    SELECT 1 FROM [CasinoSimPlatform_History].sys.indexes
                    WHERE name=N'IX_crash_bets_round_auto'
                      AND object_id=OBJECT_ID(N'[CasinoSimPlatform_History].[game].[bets]')
                )
                    CREATE INDEX IX_crash_bets_round_auto
                    ON [CasinoSimPlatform_History].[game].[bets](round_id, status, auto_cashout_multiplier)
                    INCLUDE (id, user_id, total_stake);
                """);
    }

    @Transactional(timeout = 5)
    public Long createAutoRound() {
        GameInfo game = gameJdbcRepository.findGameByCode(GAME_CODE);
        if (game == null) {
            throw new IllegalStateException("Game not found: " + GAME_CODE);
        }

        gameConfigActivationService.activateDueForNextRound(GAME_CODE, ROOM_CODE);
        GameRuleOddsConfig config = gameRuleConfigRepository.findForRoom(GAME_CODE, ROOM_CODE);
        long roundId = gameJdbcRepository.createRound(game.id(), config);
        roundConfigs.put(roundId, buildRoundConfig(config));
        jdbcTemplate.update(
                "UPDATE [CasinoSimPlatform_History].[game].[game_rounds] SET status=N'BETTING' WHERE id=?",
                roundId
        );
        return roundId;
    }

    @Transactional(timeout = 5)
    public BigDecimal startAutoFlight(Long roundId) {
        String serverSeed = UUID.randomUUID().toString();
        String clientSeed = "room-auto";
        CrashRoundConfig roundConfig = configForRound(roundId);
        BigDecimal crashPoint = crashEngine.generateCrashPoint(
                serverSeed, clientSeed, roundId, roundConfig.houseFactor());
        String hash = crashEngine.generateHash(serverSeed);

        Integer exists = jdbcTemplate.queryForObject(
                "SELECT COUNT(1) FROM [CasinoSimPlatform_History].[game].[crash_rounds] WHERE round_id=?",
                Integer.class,
                roundId
        );
        if (exists != null && exists > 0) {
            return jdbcTemplate.queryForObject(
                    "SELECT TOP 1 crash_point FROM [CasinoSimPlatform_History].[game].[crash_rounds] WHERE round_id=?",
                    BigDecimal.class,
                    roundId
            );
        }

        jdbcTemplate.update(
                "INSERT INTO [CasinoSimPlatform_History].[game].[crash_rounds] " +
                        "(round_id, crash_point, hash, seed, started_at, is_completed) VALUES (?, ?, ?, ?, ?, ?)",
                roundId,
                crashPoint,
                hash,
                serverSeed + "|" + clientSeed + "|" + roundId,
                LocalDateTime.now(),
                false
        );
        return crashPoint;
    }

    @Transactional(timeout = 5)
    public PlaceBetResponse placeBet(Long userId, PlaceBetRequest request) {
        if (request == null || request.roundId() == null || request.stake() <= 0) {
            throw new IllegalArgumentException("Invalid betting data");
        }
        CrashRoundConfig roundConfig = configForRound(request.roundId());
        if (request.stake() < roundConfig.minBet() || request.stake() > roundConfig.maxBet()) {
            throw new IllegalArgumentException("Bet amount must be between " + roundConfig.minBet()
                    + " and " + roundConfig.maxBet() + " chips under the current round rules");
        }
        BigDecimal autoCashout = normalizeAutoCashout(request.autoCashoutMultiplier(), roundConfig);

        if (!crashRoomLoopService.isAcceptingBets(ROOM_CODE)) {
            throw new IllegalStateException("Betting is not open at this time");
        }
        Long activeRoundId = crashRoomLoopService.getCurrentRoundId(ROOM_CODE);
        if (activeRoundId == null || !activeRoundId.equals(request.roundId())) {
            throw new IllegalStateException("The current round is invalid");
        }

        Integer existingBet = jdbcTemplate.queryForObject(
                "SELECT COUNT(1) FROM [CasinoSimPlatform_History].[game].[bets] WHERE round_id=? AND user_id=?",
                Integer.class,
                request.roundId(),
                userId
        );
        if (existingBet != null && existingBet > 0) {
            throw new IllegalStateException("You have already placed a bet in this round");
        }

        long walletId = walletService.ensureWallet(userId);
        long balance = walletService.getAvailableBalance(walletId);
        if (balance < request.stake()) {
            throw new InsufficientChipsException(request.stake(), balance);
        }

        // IMPORTANT: create the parent bet, configure auto-cashout and create the child
        // bet_item on the SAME Core SQL Server transaction/connection. The old flow mixed
        // the Core transaction with two independent History transactions. The Core UPDATE
        // held an X lock on game.bets while the History transaction tried to validate the
        // bet_items FK, causing SQL Server error 1222 (lock timeout) on every Crash bet.
        String clientRequestId = UUID.randomUUID().toString();
        Long betId = jdbcTemplate.queryForObject(
                "INSERT INTO [CasinoSimPlatform_History].[game].[bets] " +
                        "(round_id, user_id, total_stake, status, client_request_id, auto_cashout_multiplier) " +
                        "OUTPUT INSERTED.id VALUES (?, ?, ?, N'PLACED', ?, ?)",
                Long.class,
                request.roundId(),
                userId,
                request.stake(),
                clientRequestId,
                autoCashout
        );
        if (betId == null) {
            throw new IllegalStateException("Unable to create the Aircraft bet ticket");
        }

        jdbcTemplate.update(
                "INSERT INTO [CasinoSimPlatform_History].[game].[bet_items] " +
                        "(bet_id, bet_type_code, selection_code, stake, odds, payout, result_status) " +
                        "VALUES (?, N'CRASH', ?, ?, 1.000000, 0, N'LOSE')",
                betId,
                autoCashout == null ? "MANUAL" : "AUTO_" + autoCashout.toPlainString() + "X",
                request.stake()
        );

        walletService.debit(
                walletId,
                "CRASH_BET",
                request.stake(),
                "BET",
                betId,
                "CRASH_BET_" + betId
        );

        return new PlaceBetResponse(request.roundId(), betId, request.stake(), autoCashout);
    }

    public CashoutResponse cashout(Long userId, Long roundId, CashoutRequest request) {
        if (request == null || request.betId() <= 0) {
            throw new IllegalArgumentException("Invalid cashout data");
        }
        CrashWebSocketHandler.CrashRoundState state = requireFlyingRound(roundId);
        BigDecimal serverMultiplier = state.getCurrentMultiplier().setScale(2, RoundingMode.DOWN);
        CashoutResponse response = settleCashoutInNewTransaction(
                userId, roundId, request.betId(), serverMultiplier, false);
        leaderboardRefreshService.requestRefresh();
        return response;
    }

    /**
     * Tick realtime chỉ đọc danh sách bằng READPAST, không mở transaction dài.
     * Mỗi vé được xử lý trong một transaction REQUIRES_NEW tối đa 5 seconds remaining.
     */
    public List<CashoutResponse> processAutoCashouts(Long roundId,
                                                     BigDecimal reachedMultiplier,
                                                     BigDecimal crashPoint) {
        if (roundId == null || reachedMultiplier == null || crashPoint == null) {
            return List.of();
        }

        List<Map<String, Object>> dueBets;
        try {
            dueBets = jdbcTemplate.queryForList(
                    "SELECT TOP 50 b.id AS bet_id, b.user_id, b.auto_cashout_multiplier " +
                            "FROM [CasinoSimPlatform_History].[game].[bets] b " +
                            "WHERE b.round_id=? AND b.status=N'PLACED' " +
                            "AND b.auto_cashout_multiplier IS NOT NULL " +
                            "AND b.auto_cashout_multiplier<=? AND b.auto_cashout_multiplier<? " +
                            "AND NOT EXISTS (SELECT 1 FROM [CasinoSimPlatform_History].[game].[crash_cashouts] c WITH (READPAST) WHERE c.bet_id=b.id) " +
                            "ORDER BY b.auto_cashout_multiplier ASC, b.id ASC",
                    roundId, reachedMultiplier, crashPoint
            );
        } catch (DataAccessException ex) {
            return List.of();
        }

        List<CashoutResponse> responses = new ArrayList<>();
        for (Map<String, Object> row : dueBets) {
            long betId = ((Number) row.get("bet_id")).longValue();
            long userId = ((Number) row.get("user_id")).longValue();
            BigDecimal target = new BigDecimal(String.valueOf(row.get("auto_cashout_multiplier")))
                    .setScale(2, RoundingMode.DOWN);
            try {
                CashoutResponse response = settleCashoutInNewTransaction(
                        userId, roundId, betId, target, true);
                responses.add(response);
                try {
                    webSocketHandler.broadcastAutoCashout(ROOM_CODE, response);
                } catch (Exception ignored) {
                    // Gửi realtime lỗi không được rollback tiền thắng.
                }
            } catch (IllegalStateException | DataAccessException ignored) {
                // Manual cashout có thể wins race hoặc row đang bị khóa; tick sau sẽ thử lại.
            }
        }

        if (!responses.isEmpty()) leaderboardRefreshService.requestRefresh();
        return responses;
    }

    private CashoutResponse settleCashoutInNewTransaction(long userId,
                                                           Long roundId,
                                                           long betId,
                                                           BigDecimal multiplier,
                                                           boolean automatic) {
        requireFlyingRound(roundId);
        CashoutResponse response = crashTransaction.execute(status ->
                settleCashoutLocked(userId, roundId, betId, multiplier, automatic));
        if (response == null) throw new IllegalStateException("Unable to process cashout");
        return response;
    }

    private CashoutResponse settleCashoutLocked(long userId,
                                                 Long roundId,
                                                 long betId,
                                                 BigDecimal multiplier,
                                                 boolean automatic) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT TOP 1 total_stake FROM [CasinoSimPlatform_History].[game].[bets] " +
                        "WITH (UPDLOCK, ROWLOCK, READPAST) " +
                        "WHERE id=? AND user_id=? AND round_id=? AND status=N'PLACED'",
                betId, userId, roundId
        );
        if (rows.isEmpty()) {
            throw new IllegalStateException("No valid bet was found, or the bet has already been processed");
        }
        long stake = ((Number) rows.get(0).get("total_stake")).longValue();

        Integer existingCashout = jdbcTemplate.queryForObject(
                "SELECT COUNT(1) FROM [CasinoSimPlatform_History].[game].[crash_cashouts] WITH (READPAST) WHERE bet_id=?",
                Integer.class, betId
        );
        if (existingCashout != null && existingCashout > 0) {
            throw new IllegalStateException("This bet has already been cashed out");
        }

        Long crashRoundPk = jdbcTemplate.queryForObject(
                "SELECT TOP 1 id FROM [CasinoSimPlatform_History].[game].[crash_rounds] WITH (READPAST) WHERE round_id=?",
                Long.class, roundId
        );
        if (crashRoundPk == null) throw new IllegalStateException("Crash round not found");

        BigDecimal settledMultiplier = multiplier.setScale(2, RoundingMode.DOWN);
        long cashoutAmount = settledMultiplier.multiply(BigDecimal.valueOf(stake)).longValue();
        long walletId = walletService.ensureWallet(userId);

        jdbcTemplate.update(
                "INSERT INTO [CasinoSimPlatform_History].[game].[crash_cashouts] " +
                        "(crash_round_id, user_id, bet_id, cashout_multiplier, cashout_amount, cashout_at) " +
                        "VALUES (?, ?, ?, ?, ?, SYSUTCDATETIME())",
                crashRoundPk, userId, betId, settledMultiplier, cashoutAmount
        );
        walletService.credit(walletId, "CRASH_WIN", cashoutAmount, "BET", betId, "CRASH_CASHOUT_" + betId);
        jdbcTemplate.update(
                "UPDATE [CasinoSimPlatform_History].[game].[bet_items] " +
                        "SET payout=?, odds=?, result_status=N'WIN' WHERE bet_id=?",
                cashoutAmount, settledMultiplier, betId
        );
        jdbcTemplate.update(
                "UPDATE [CasinoSimPlatform_History].[game].[bets] " +
                        "SET status=N'SETTLED', settled_at=SYSUTCDATETIME() WHERE id=? AND status=N'PLACED'",
                betId
        );
        return new CashoutResponse(roundId, betId, settledMultiplier, cashoutAmount, automatic);
    }

    private CrashWebSocketHandler.CrashRoundState requireFlyingRound(Long roundId) {
        CrashWebSocketHandler.CrashRoundState state = webSocketHandler.getState(ROOM_CODE);
        if (state == null || !state.isFlying()) {
            throw new IllegalStateException("The round has ended or has not started");
        }
        if (state.getRoundId() == null || roundId == null || !roundId.equals(state.getRoundId())) {
            throw new IllegalStateException("Round mismatch");
        }
        return state;
    }

    public boolean completeRound(Long roundId, BigDecimal crashPoint) {
        try {
            Boolean completed = crashTransaction.execute(status -> {
                LocalDateTime now = LocalDateTime.now();
                jdbcTemplate.update(
                        "UPDATE [CasinoSimPlatform_History].[game].[crash_rounds] " +
                                "SET crashed_at=COALESCE(crashed_at, ?), is_completed=1 " +
                                "WHERE round_id=? AND is_completed=0",
                        now, roundId
                );
                jdbcTemplate.update(
                        "IF NOT EXISTS (SELECT 1 FROM [CasinoSimPlatform_History].[game].[crash_history] WITH (UPDLOCK, HOLDLOCK) WHERE round_id=?) " +
                                "INSERT INTO [CasinoSimPlatform_History].[game].[crash_history] " +
                                "(round_id, crash_point, crashed_at, created_at) VALUES (?, ?, ?, ?)",
                        roundId, roundId, crashPoint, now, now
                );
                jdbcTemplate.update(
                        "UPDATE bi SET bi.payout=0, bi.result_status=N'LOSE' " +
                                "FROM [CasinoSimPlatform_History].[game].[bet_items] bi " +
                                "JOIN [CasinoSimPlatform_History].[game].[bets] b ON b.id=bi.bet_id " +
                                "LEFT JOIN [CasinoSimPlatform_History].[game].[crash_cashouts] c ON c.bet_id=b.id " +
                                "WHERE b.round_id=? AND c.bet_id IS NULL",
                        roundId
                );
                jdbcTemplate.update(
                        "UPDATE b SET b.status=N'SETTLED', b.settled_at=SYSUTCDATETIME() " +
                                "FROM [CasinoSimPlatform_History].[game].[bets] b " +
                                "LEFT JOIN [CasinoSimPlatform_History].[game].[crash_cashouts] c ON c.bet_id=b.id " +
                                "WHERE b.round_id=? AND b.status=N'PLACED' AND c.bet_id IS NULL",
                        roundId
                );
                jdbcTemplate.update(
                        "UPDATE [CasinoSimPlatform_History].[game].[game_rounds] " +
                                "SET status=N'SETTLED', settled_at=SYSUTCDATETIME(), outcome_json=? WHERE id=?",
                        buildOutcomeJson(crashPoint, roundId), roundId
                );
                return Boolean.TRUE;
            });
            roundConfigs.remove(roundId);
            return Boolean.TRUE.equals(completed);
        } catch (DataAccessException ex) {
            return false;
        }
    }

    public Map<String, Object> getRoomSnapshot(Long userId) {
        String phase = crashRoomLoopService.getPhase(ROOM_CODE);
        Long roundId = crashRoomLoopService.getCurrentRoundId(ROOM_CODE);
        CrashWebSocketHandler.CrashRoundState flyingState = webSocketHandler.getState(ROOM_CODE);

        BigDecimal multiplier = BigDecimal.valueOf(1.00);
        if (flyingState != null && flyingState.getCurrentMultiplier() != null) {
            multiplier = flyingState.getCurrentMultiplier().setScale(2, RoundingMode.DOWN);
            if (flyingState.getRoundId() != null) {
                roundId = flyingState.getRoundId();
            }
        }

        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("roomCode", ROOM_CODE);
        snapshot.put("phase", phase);
        snapshot.put("roundId", roundId);
        snapshot.put("secondsLeft", crashRoomLoopService.getSecondsLeft(ROOM_CODE));
        snapshot.put("multiplier", multiplier);
        snapshot.put("acceptingBets", crashRoomLoopService.isAcceptingBets(ROOM_CODE));
        if (roundId != null) {
            CrashRoundConfig roundConfig = configForRound(roundId);
            snapshot.put("minBet", roundConfig.minBet());
            snapshot.put("maxBet", roundConfig.maxBet());
            snapshot.put("maxAutoCashout", roundConfig.maxAutoCashout());
            snapshot.put("ruleConfig", roundConfig.payload());
        }

        if (userId != null) {
            long walletId = walletService.ensureWallet(userId);
            snapshot.put("balance", walletService.getAvailableBalance(walletId));

            if (roundId != null) {
                List<Map<String, Object>> bets = jdbcTemplate.queryForList(
                        "SELECT TOP 1 b.id AS bet_id, b.total_stake AS stake, b.auto_cashout_multiplier, " +
                                "c.cashout_multiplier, c.cashout_amount " +
                                "FROM [CasinoSimPlatform_History].[game].[bets] b " +
                                "LEFT JOIN [CasinoSimPlatform_History].[game].[crash_cashouts] c ON c.bet_id=b.id " +
                                "WHERE b.round_id=? AND b.user_id=? ORDER BY b.id DESC",
                        roundId,
                        userId
                );
                if (!bets.isEmpty()) {
                    Map<String, Object> bet = bets.get(0);
                    snapshot.put("betId", bet.get("bet_id"));
                    snapshot.put("stake", bet.get("stake"));
                    snapshot.put("autoCashoutMultiplier", bet.get("auto_cashout_multiplier"));
                    snapshot.put("cashoutMultiplier", bet.get("cashout_multiplier"));
                    snapshot.put("cashoutAmount", bet.get("cashout_amount"));
                    snapshot.put("hasActiveBet", bet.get("cashout_amount") == null && "FLYING".equals(phase));
                    snapshot.put("hasCashedOut", bet.get("cashout_amount") != null);
                }
            }
        }
        return snapshot;
    }

    public List<Map<String, Object>> getRecentHistory() {
        return jdbcTemplate.queryForList(
                "SELECT TOP 20 round_id, crash_point, crashed_at " +
                        "FROM [CasinoSimPlatform_History].[game].[crash_history] WITH (READPAST) ORDER BY crashed_at DESC"
        );
    }

    public int getCountdownSeconds(Long roundId) {
        return configForRound(roundId).countdownSeconds();
    }

    private BigDecimal normalizeAutoCashout(BigDecimal value, CrashRoundConfig roundConfig) {
        if (value == null) {
            return null;
        }
        BigDecimal normalized = value.setScale(2, RoundingMode.DOWN);
        BigDecimal max = roundConfig == null ? DEFAULT_MAX_AUTO_CASHOUT : roundConfig.maxAutoCashout();
        if (normalized.compareTo(MIN_AUTO_CASHOUT) < 0 || normalized.compareTo(max) > 0) {
            throw new IllegalArgumentException("Auto cashout must be between 1.01x and " + max.toPlainString() + "x");
        }
        return normalized;
    }

    private CrashRoundConfig configForRound(Long roundId) {
        if (roundId == null) return defaultRoundConfig();
        CrashRoundConfig cached = roundConfigs.get(roundId);
        if (cached != null) return cached;

        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT TOP 1 rule_snapshot_json, odds_snapshot_json, binding_id, ruleset_id, odds_profile_id " +
                        "FROM [CasinoSimPlatform_History].[game].[game_rounds] WHERE id=?",
                roundId);
        if (rows.isEmpty()) return defaultRoundConfig();
        Map<String, Object> row = rows.get(0);
        Map<String, Object> rules = parseJson(row.get("rule_snapshot_json"));
        Map<String, Object> odds = parseJson(row.get("odds_snapshot_json"));
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("bindingId", row.get("binding_id"));
        payload.put("rulesetId", row.get("ruleset_id"));
        payload.put("oddsProfileId", row.get("odds_profile_id"));
        payload.put("rules", rules);
        payload.put("odds", odds);
        CrashRoundConfig loaded = buildRoundConfig(rules, odds, payload);
        roundConfigs.put(roundId, loaded);
        return loaded;
    }

    private CrashRoundConfig buildRoundConfig(GameRuleOddsConfig source) {
        Map<String, Object> rules = parseJson(source == null ? null : source.ruleConfigJson());
        Map<String, Object> odds = parseJson(source == null ? null : source.oddsParamsJson());
        Map<String, Object> payload = source == null ? Map.of() : source.toPayload(rules, odds);
        return buildRoundConfig(rules, odds, payload);
    }

    private CrashRoundConfig buildRoundConfig(Map<String, Object> rules,
                                              Map<String, Object> odds,
                                              Map<String, Object> payload) {
        long minBet = clampLong(rules.get("minBet"), 10L, 1L, 1_000_000_000L);
        long maxBet = clampLong(rules.get("maxBet"), 60_000L, minBet, 1_000_000_000L);
        int countdown = (int) clampLong(rules.get("countdownSeconds"), 5L, 2L, 60L);
        BigDecimal maxAuto = clampDecimal(rules.get("maxAutoCashout"), DEFAULT_MAX_AUTO_CASHOUT,
                MIN_AUTO_CASHOUT, new BigDecimal("1000000"));
        BigDecimal houseFactor = clampDecimal(odds.get("houseFactor"), new BigDecimal("0.99"),
                new BigDecimal("0.01"), BigDecimal.ONE);
        return new CrashRoundConfig(minBet, maxBet, countdown, maxAuto, houseFactor,
                payload == null ? Map.of() : payload);
    }

    private CrashRoundConfig defaultRoundConfig() {
        return new CrashRoundConfig(10L, 60_000L, 5, DEFAULT_MAX_AUTO_CASHOUT,
                new BigDecimal("0.99"), Map.of());
    }

    private Map<String, Object> parseJson(Object raw) {
        if (raw == null || String.valueOf(raw).isBlank()) return Map.of();
        try {
            Map<String, Object> parsed = mapper.readValue(String.valueOf(raw),
                    new TypeReference<Map<String, Object>>() {});
            return parsed == null ? Map.of() : parsed;
        } catch (Exception ignored) {
            return Map.of();
        }
    }

    private long clampLong(Object value, long fallback, long min, long max) {
        long parsed = fallback;
        if (value instanceof Number n) parsed = n.longValue();
        else if (value != null) {
            try { parsed = Long.parseLong(String.valueOf(value).trim()); } catch (Exception ignored) { }
        }
        return Math.max(min, Math.min(max, parsed));
    }

    private BigDecimal clampDecimal(Object value,
                                    BigDecimal fallback,
                                    BigDecimal min,
                                    BigDecimal max) {
        BigDecimal parsed = fallback;
        if (value != null) {
            try { parsed = new BigDecimal(String.valueOf(value).trim()); } catch (Exception ignored) { }
        }
        if (parsed.compareTo(min) < 0) return min;
        if (parsed.compareTo(max) > 0) return max;
        return parsed;
    }

    private String buildOutcomeJson(BigDecimal crashPoint, Long roundId) {
        String cp = crashPoint == null ? "0" : crashPoint.toPlainString();
        return "{\"game\":\"CRASH\",\"roundId\":" + roundId + ",\"crashPoint\":" + cp + "}";
    }
}
