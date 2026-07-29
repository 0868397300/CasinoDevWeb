package sopvn.demo.game.service;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import sopvn.demo.core.service.WalletService;
import sopvn.demo.game.dto.GameInfo;
import sopvn.demo.game.dto.GameRuleOddsConfig;
import sopvn.demo.game.repository.GameJdbcRepository;
import sopvn.demo.game.repository.GameRuleConfigRepository;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

@Service
public class BaccaratAiService {

    private static final String GAME_CODE = "BACCARAT_01";
    private static final int BETTING_SECONDS = 18;
    private static final int LOCKED_SECONDS = 2;
    private static final int DEALING_SECONDS = 6;
    private static final int SETTLED_SECONDS = 7;
    private static final int SHOE_DECKS = 8;
    private static final long TABLE_BROADCAST_INTERVAL_MS = 1_000L;
    private static final long ROOM_RELOAD_INTERVAL_MS = 5_000L;

    private static final Set<String> MAIN_SELECTIONS = Set.of("PLAYER", "BANKER", "TIE");
    private static final Set<String> PAIR_SELECTIONS = Set.of("PLAYER_PAIR", "BANKER_PAIR");
    private static final Set<String> SIZE_SELECTIONS = Set.of("BIG", "SMALL");
    private static final Set<String> DRAGON_SELECTIONS = Set.of("P_DRAGON", "B_DRAGON");

    private final GameCatalogService gameCatalogService;
    private final GameJdbcRepository repo;
    private final WalletService walletService;
    private final LeaderBoardService leaderBoardService;
        private final GameRealtimePublisher realtimePublisher;
    private final GameRuleConfigRepository ruleConfigRepository;
    private final GameConfigActivationService gameConfigActivationService;
    private final ObjectMapper mapper = new ObjectMapper();

    private final Map<String, RoomRuntime> runtimes = new ConcurrentHashMap<>();
    private volatile GameInfo baccaratGame;
    private volatile long lastTablesBroadcastAt;
    private volatile long lastRoomReloadAt;
    private final ExecutorService leaderboardExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "baccarat-leaderboard-refresh");
        thread.setDaemon(true);
        return thread;
    });
    private final AtomicBoolean leaderboardRefreshQueued = new AtomicBoolean();

    public BaccaratAiService(GameCatalogService gameCatalogService,
                             GameJdbcRepository repo,
                             WalletService walletService,
                             GameRealtimePublisher realtimePublisher,
                             LeaderBoardService leaderBoardService,
                             GameRuleConfigRepository ruleConfigRepository,
                             GameConfigActivationService gameConfigActivationService) {
        this.gameCatalogService = gameCatalogService;
        this.repo = repo;
        this.walletService = walletService;
        this.leaderBoardService = leaderBoardService;
        this.realtimePublisher = realtimePublisher;
        this.ruleConfigRepository = ruleConfigRepository;
        this.gameConfigActivationService = gameConfigActivationService;
    }

    public record TableSummary(
            String roomCode,
            String roomName,
            String dealerName,
            long minBet,
            long maxBet,
            int maxPlayers,
            String status,
            boolean roomFull,
            boolean canEnter,
            String phase,
            long roundNo,
            int countdownSeconds,
            String lastWinner,
            int shoeRemaining,
            boolean shufflePending,
            long totalBetAmount,
            int totalPlayers,
            List<String> previewRoad,
            int playerWins,
            int bankerWins,
            int tieWins,
            Map<String, Object> ruleConfig
    ) {}

    public record BetChip(String selectionCode, long amount) {}

    public record PlaceBetRequest(String clientRequestId, List<BetChip> chips) {}

    public record PlaceBetResponse(
            long roundId,
            long betId,
            long totalStake,
            long balanceAfter,
            int countdownSeconds,
            Map<String, Long> selectionTotals
    ) {}

    public record RoomState(
            String roomCode,
            String roomName,
            String dealerName,
            String phase,
            long roundId,
            long roundNo,
            int countdownSeconds,
            long minBet,
            long maxBet,
            int shoeRemaining,
            int cutCardAt,
            boolean shufflePending,
            boolean shoeShuffling,
            List<Map<String, Object>> playerCards,
            List<Map<String, Object>> bankerCards,
            int playerVisibleCount,
            int bankerVisibleCount,
            int playerScore,
            int bankerScore,
            String winner,
            boolean playerPair,
            boolean bankerPair,
            int totalCards,
            String winnerLabel,
            Map<String, Long> betTotals,
            long totalBetAmount,
            int totalPlayers,
            List<String> winningSelections,
            String announcement,
            String dealerMood,
            String dealerAnimState,
            String dealerVoiceKey,
            String dealerVoiceText,
            long dealerVoiceDurationMs,
            List<Map<String, Object>> beadRoad,
            List<Map<String, Object>> bigRoad,
            List<Map<String, Object>> bigEyeRoad,
            List<Map<String, Object>> smallRoad,
            List<Map<String, Object>> cockroachRoad,
            List<Map<String, Object>> recentEvents,
            Map<String, Object> ruleConfig,
            Long currentBalance,
            Long userStake,
            Long userPayout,
            Long userNet,
            String userMainSelection,
            String userBetStatus,
            String userResultText,
            List<TableSummary> tables
    ) {}

    private enum Phase {
        BETTING,
        LOCKED,
        DEALING,
        SETTLED
    }

    private static final class RoomRuntime {
        final Object lock = new Object();
        final long roomId;
        final String roomCode;
        final String roomName;
        final long baseMinBet;
        final long baseMaxBet;
        long effectiveMinBet;
        long effectiveMaxBet;
        int bettingSeconds = BETTING_SECONDS;
        int lockedSeconds = LOCKED_SECONDS;
        int dealingSeconds = DEALING_SECONDS;
        int settledSeconds = SETTLED_SECONDS;
        boolean enablePairBets = true;
        boolean enableSizeBets = true;
        boolean enableDragonBets = true;
        final String dealerName;
        final Deque<Card> shoe = new ArrayDeque<>();
        final int maxPlayers;
        final String status;
        int cutCardAt;
        boolean shufflePending;
        LocalDateTime shuffleFxUntil;
        long currentRoundId;
        long currentRoundNo;
        Phase phase = Phase.SETTLED;
        LocalDateTime closeBetsAt;
        LocalDateTime dealStartedAt;
        LocalDateTime dealingUntil;
        LocalDateTime settledAt;
        BaccaratOutcome currentOutcome;
        volatile GameRuleOddsConfig ruleOddsConfig;
        volatile Map<String, Object> rulePayload = Map.of();
        volatile Map<String, BigDecimal> odds = Map.of();

        RoomRuntime(GameJdbcRepository.BaccaratRoomRow row, String dealerName) {
            this.roomId = row.roomId();
            this.roomCode = row.roomCode();
            this.roomName = row.name();
            this.baseMinBet = row.minBet();
            this.baseMaxBet = row.maxBet();
            this.effectiveMinBet = row.minBet();
            this.effectiveMaxBet = row.maxBet();
            this.dealerName = dealerName;
            this.maxPlayers = row.maxPlayers() == null ? 0 : row.maxPlayers();
            this.status = row.status() == null ? "ACTIVE" : row.status();
        }
    }

    private record Card(String rank, String suit, int point) {}

    private record BaccaratOutcome(
            List<Card> playerCards,
            List<Card> bankerCards,
            int playerScore,
            int bankerScore,
            String winner,
            boolean playerPair,
            boolean bankerPair,
            int totalCards,
            boolean natural,
            String seed,
            String hash
    ) {}

    private record BigRoadEntry(String winner, int tieCount) {}

    private record LogicalCell(int col, int row, BigRoadEntry entry) {}

    @PostConstruct
    public void init() {
        loadRooms();
    }

    @Scheduled(fixedDelay = 400L, initialDelay = 1200L)
    public void tick() {
        loadRooms();
        List<TableSummary> tableSnapshots = new ArrayList<>();
        for (RoomRuntime runtime : runtimes.values()) {
            try {
                synchronized (runtime.lock) {
                    // Build only one snapshot for each room per tick. The previous version
                    // built and published a second snapshot when updating the lobby, causing
                    // repeated History queries and a growing WebSocket queue.
                    RoomState snapshot = getRoomStateSnapshot(runtime.roomCode, null);
                    realtimePublisher.publishBaccaratRoom(runtime.roomCode, snapshot);
                    tableSnapshots.add(toSummary(runtime, snapshot));
                }
            } catch (Exception ex) {
                tableSnapshots.add(toBasicSummary(runtime));
            }
        }

        long now = System.currentTimeMillis();
        if (now - lastTablesBroadcastAt >= TABLE_BROADCAST_INTERVAL_MS) {
            tableSnapshots.sort(Comparator.comparing(TableSummary::roomCode));
            realtimePublisher.publishBaccaratTables(tableSnapshots);
            lastTablesBroadcastAt = now;
        }
    }

    public List<TableSummary> listTables() {
        loadRooms();
        List<TableSummary> out = new ArrayList<>();
        for (RoomRuntime runtime : runtimes.values()) {
            synchronized (runtime.lock) {
                try {
                    RoomState snapshot = getRoomStateSnapshot(runtime.roomCode, null);
                    // The lobby API only reads the snapshot; it does not republish the room state.
                    out.add(toSummary(runtime, snapshot));
                } catch (Exception ex) {
                    out.add(toBasicSummary(runtime));
                }
            }
        }
        out.sort(Comparator.comparing(TableSummary::roomCode));
        return out;
    }

    public List<TableSummary> listTablesSnapshot() {
        return listTables();
    }

    public RoomState getRoomStateSnapshot(String roomCode) {
        return getRoomState(roomCode, null);
    }

    public RoomState getRoomStateSnapshot(String roomCode, Long viewerUserId) {
        return getRoomState(roomCode, viewerUserId);
    }

    public RoomState getRoomState(String roomCode) {
        return getRoomState(roomCode, null);
    }

    public RoomState getRoomState(String roomCode, Long viewerUserId) {
        RoomRuntime runtime = getRuntime(roomCode);
        synchronized (runtime.lock) {
            ensureRound(runtime);
            advanceRoom(runtime);

            Map<String, Long> totals = repo.sumRoundSelectionTotals(runtime.currentRoundId);
            int totalPlayers = repo.countPlayersInRound(runtime.currentRoundId);
            LocalDateTime lastShuffleAt = repo.findLastShuffleAt(runtime.roomId);
            List<GameJdbcRepository.RoundOutcomeRow> history = filterHistorySince(repo.findRecentSettledOutcomes(runtime.roomId, 120), lastShuffleAt);
            List<String> winnerSequence = buildWinnerSequence(history);
            List<List<String>> winnerColumns = buildColumns(winnerSequence);

            List<Map<String, Object>> beadRoad = buildBeadRoad(history);
            List<Map<String, Object>> bigRoad = buildBigRoad(history);
            List<Map<String, Object>> bigEyeRoad = buildDerivedRoad(winnerColumns, 1, "Big Eye Boy");
            List<Map<String, Object>> smallRoad = buildDerivedRoad(winnerColumns, 2, "Small Road");
            List<Map<String, Object>> cockroachRoad = buildDerivedRoad(winnerColumns, 3, "Cockroach Pig");
            List<Map<String, Object>> recentEvents = repo.findRecentRoomEvents(runtime.roomId, 20);

            BaccaratOutcome outcome = runtime.currentOutcome;
            long totalBetAmount = totals.values().stream().mapToLong(Long::longValue).sum();
            int playerVisibleCount = visibleCardCount(runtime, true);
            int bankerVisibleCount = visibleCardCount(runtime, false);

            String dealerAnimState = dealerAnimState(runtime, outcome);
            String dealerVoiceKey = dealerVoiceKey(runtime, outcome);
            String dealerVoiceText = dealerVoiceText(runtime, outcome);

            Long currentBalance = null;
            Long userStake = null;
            Long userPayout = null;
            Long userNet = null;
            String userMainSelection = null;
            String userBetStatus = null;
            String userResultText = null;
            if (viewerUserId != null) {
                long walletId = walletService.ensureWallet(viewerUserId);
                currentBalance = walletService.getAvailableBalance(walletId);
                userMainSelection = findLockedMainSelection(runtime.currentRoundId, viewerUserId);
                GameJdbcRepository.UserRoundSummary userSummary = repo.findUserRoundSummary(runtime.currentRoundId, viewerUserId);
                if (userSummary != null) {
                    userStake = userSummary.totalStake();
                    userPayout = userSummary.totalPayout();
                    userNet = userPayout - userStake;
                    userBetStatus = userSummary.status();
                    if ("SETTLED".equalsIgnoreCase(userBetStatus)) {
                        if (userNet > 0) {
                            userResultText = "Won +" + userNet + " CHIP";
                        } else if (userNet < 0) {
                            userResultText = "Lost " + userNet + " CHIP";
                        } else {
                            userResultText = "Refund ±0 CHIP";
                        }
                    } else if ("PLACED".equalsIgnoreCase(userBetStatus)) {
                        userResultText = "Bet placed -" + userStake + " CHIP";
                    }
                }
            }

            return new RoomState(
                    runtime.roomCode,
                    runtime.roomName,
                    runtime.dealerName,
                    runtime.phase.name(),
                    runtime.currentRoundId,
                    runtime.currentRoundNo,
                    secondsLeft(runtime),
                    runtime.effectiveMinBet,
                    runtime.effectiveMaxBet,
                    runtime.shoe.size(),
                    runtime.cutCardAt,
                    runtime.shufflePending,
                    isShoeShuffling(runtime),
                    outcome != null ? toCardMaps(outcome.playerCards()) : List.of(),
                    outcome != null ? toCardMaps(outcome.bankerCards()) : List.of(),
                    playerVisibleCount,
                    bankerVisibleCount,
                    outcome != null && playerVisibleCount >= Math.min(2, outcome.playerCards().size()) ? outcome.playerScore() : 0,
                    outcome != null && bankerVisibleCount >= Math.min(2, outcome.bankerCards().size()) ? outcome.bankerScore() : 0,
                    outcome != null ? outcome.winner() : null,
                    outcome != null && outcome.playerPair(),
                    outcome != null && outcome.bankerPair(),
                    outcome != null ? outcome.totalCards() : 0,
                    outcome != null ? winnerLabel(outcome.winner()) : "Waiting",
                    totals,
                    totalBetAmount,
                    totalPlayers,
                    outcome != null ? winningSelections(outcome) : List.of(),
                    buildAnnouncement(runtime, outcome, totalPlayers, totalBetAmount),
                    dealerMood(runtime, outcome),
                    dealerAnimState,
                    dealerVoiceKey,
                    dealerVoiceText,
                    speechDuration(dealerVoiceText),
                    beadRoad,
                    bigRoad,
                    bigEyeRoad,
                    smallRoad,
                    cockroachRoad,
                    recentEvents,
                    runtime.rulePayload,
                    currentBalance,
                    userStake,
                    userPayout,
                    userNet,
                    userMainSelection,
                    userBetStatus,
                    userResultText,
                    List.of()
            );
        }
    }

    public PlaceBetResponse placeBet(String roomCode, long userId, PlaceBetRequest req) {
        if (req == null || req.chips() == null || req.chips().isEmpty()) {
            throw new IllegalArgumentException("Bet data is missing.");
        }

        RoomRuntime runtime = getRuntime(roomCode);
        synchronized (runtime.lock) {
            ensureRound(runtime);
            advanceRoom(runtime);

            if (runtime.phase != Phase.BETTING || secondsLeft(runtime) <= 0) {
                repo.insertRoomEvent(runtime.roomId, runtime.currentRoundId, "BET_REJECTED", json(Map.of(
                        "reason", "BETTING_CLOSED",
                        "userId", userId,
                        "roomCode", runtime.roomCode
                )));
                throw new IllegalStateException("The betting time for this table has ended.");
            }

            List<BetChip> normalized = normalizeBets(runtime, req.chips());
            String requestedMainSelection = mainSelectionFrom(normalized);
            String lockedMainSelection = findLockedMainSelection(runtime.currentRoundId, userId);
            if (requestedMainSelection != null
                    && lockedMainSelection != null
                    && !lockedMainSelection.equals(requestedMainSelection)) {
                throw new IllegalStateException(
                        "You have already bet on " + winnerLabel(lockedMainSelection)
                                + " in this round, so you cannot switch to "
                                + winnerLabel(requestedMainSelection) + ".");
            }
            long totalStake = normalized.stream().mapToLong(BetChip::amount).sum();
            if (totalStake < runtime.effectiveMinBet) {
                throw new IllegalArgumentException("The total bet is below the table minimum.");
            }
            if (totalStake > runtime.effectiveMaxBet * 6L) {
                throw new IllegalArgumentException("The total bet exceeds the allowed limit.");
            }

            for (BetChip chip : normalized) {
                if (chip.amount() <= 0) {
                    throw new IllegalArgumentException("The bet amount is invalid.");
                }
                if (chip.amount() > runtime.effectiveMaxBet) {
                    throw new IllegalArgumentException("A betting selection exceeds the table maximum.");
                }
            }

            long walletId = walletService.ensureWallet(userId);
            long balance = walletService.getAvailableBalance(walletId);
            if (balance < totalStake) {
                throw new IllegalStateException("Insufficient balance to place the bet.");
            }

            String clientRequestId = req.clientRequestId() == null || req.clientRequestId().isBlank()
                    ? UUID.randomUUID().toString()
                    : req.clientRequestId().trim();

            long betId = repo.createBaccaratBet(runtime.currentRoundId, userId, totalStake, clientRequestId);
            try {
                for (BetChip chip : normalized) {
                    repo.createBaccaratBetItem(
                            betId,
                            betTypeCode(chip.selectionCode()),
                            chip.selectionCode(),
                            chip.amount(),
                            oddsForSelection(runtime, chip.selectionCode())
                    );
                }
                walletService.debit(walletId, "BACCARAT_BET", totalStake, "BET", betId, "BAC_BET_" + betId);
                repo.insertRoomEvent(runtime.roomId, runtime.currentRoundId, "BET_ACCEPTED", json(Map.of(
                        "userId", userId,
                        "betId", betId,
                        "totalStake", totalStake,
                        "selections", normalized
                )));
            } catch (RuntimeException ex) {
                repo.markBetCancelled(betId);
                repo.insertRoomEvent(runtime.roomId, runtime.currentRoundId, "BET_REJECTED", json(Map.of(
                        "userId", userId,
                        "betId", betId,
                        "reason", Objects.toString(ex.getMessage(), "UNKNOWN")
                )));
                throw ex;
            }

            Map<String, Long> totals = repo.sumRoundSelectionTotals(runtime.currentRoundId);
            long balanceAfter = walletService.getAvailableBalance(walletId);
            return new PlaceBetResponse(
                    runtime.currentRoundId,
                    betId,
                    totalStake,
                    balanceAfter,
                    secondsLeft(runtime),
                    totals
            );
        }
    }

    private void loadRooms() {
        long now = System.currentTimeMillis();
        if (!runtimes.isEmpty() && now - lastRoomReloadAt < ROOM_RELOAD_INTERVAL_MS) {
            return;
        }
        // The room table is the source of truth for the Baccarat lobby. Do not
        // suppress all rooms just because the catalog cache is warming up.

        List<GameJdbcRepository.BaccaratRoomRow> rows;
        try {
            rows = repo.listBaccaratRooms(GAME_CODE);
        } catch (Exception ex) {
            // Preserve the last known runtimes and retry on the next request/tick.
            return;
        }

        Set<String> activeCodes = rows.stream()
                .map(GameJdbcRepository.BaccaratRoomRow::roomCode)
                .collect(Collectors.toSet());

        runtimes.keySet().removeIf(code -> !activeCodes.contains(code));

        AtomicInteger idx = new AtomicInteger(0);
        for (GameJdbcRepository.BaccaratRoomRow row : rows) {
            runtimes.computeIfAbsent(row.roomCode(), key -> {
                RoomRuntime created = new RoomRuntime(row, dealerNameFor(idx.incrementAndGet(), row.roomCode()));
                shuffleShoe(created, true);
                return created;
            });
        }
        lastRoomReloadAt = now;
    }

    private void refreshRuleConfig(RoomRuntime runtime) {
        try {
            GameRuleOddsConfig cfg = ruleConfigRepository.findForRoom(GAME_CODE, runtime.roomCode);
            runtime.ruleOddsConfig = cfg;
            Map<String, Object> ruleMap = parseJsonMap(cfg == null ? null : cfg.ruleConfigJson());
            Map<String, Object> oddsMap = parseJsonMap(cfg == null ? null : cfg.oddsParamsJson());

            // Freeze the operating rules for the entire new round. These values are
            // reloaded only in openRound and do not change while accepting bets or dealing cards.
            runtime.effectiveMinBet = clampLong(ruleMap.get("minBet"), runtime.baseMinBet, 1L, 1_000_000_000L);
            runtime.effectiveMaxBet = clampLong(ruleMap.get("maxBet"), runtime.baseMaxBet,
                    runtime.effectiveMinBet, 1_000_000_000L);
            runtime.bettingSeconds = clampInt(ruleMap.get("bettingSeconds"), BETTING_SECONDS, 5, 120);
            runtime.lockedSeconds = clampInt(ruleMap.get("lockedSeconds"), LOCKED_SECONDS, 0, 20);
            runtime.dealingSeconds = clampInt(ruleMap.get("dealingSeconds"), DEALING_SECONDS, 1, 30);
            runtime.settledSeconds = clampInt(ruleMap.get("settledSeconds"), SETTLED_SECONDS, 1, 30);
            runtime.enablePairBets = booleanValue(ruleMap.get("enablePairBets"), true);
            runtime.enableSizeBets = booleanValue(ruleMap.get("enableSizeBets"), true);
            runtime.enableDragonBets = booleanValue(ruleMap.get("enableDragonBets"), true);

            runtime.rulePayload = cfg == null ? Map.of() : cfg.toPayload(ruleMap, oddsMap);
            runtime.odds = toOddsMap(oddsMap);
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to finalize the Baccarat configuration for the new round. The new round was not opened to prevent using incorrect rules or odds.", ex);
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

    private int clampInt(Object value, int fallback, int min, int max) {
        long parsed = clampLong(value, fallback, min, max);
        return (int) parsed;
    }

    private boolean booleanValue(Object value, boolean fallback) {
        if (value instanceof Boolean b) return b;
        if (value == null) return fallback;
        String normalized = String.valueOf(value).trim().toLowerCase(Locale.ROOT);
        if ("true".equals(normalized) || "1".equals(normalized)) return true;
        if ("false".equals(normalized) || "0".equals(normalized)) return false;
        return fallback;
    }

    private Map<String, Object> parseJsonMap(String json) {
        if (json == null || json.isBlank()) return Map.of();
        try {
            Map<String, Object> parsed = mapper.readValue(json, new TypeReference<Map<String, Object>>() {});
            return parsed == null ? Map.of() : parsed;
        } catch (Exception ex) {
            return Map.of();
        }
    }

    private Map<String, BigDecimal> defaultOddsMap() {
        Map<String, BigDecimal> out = new LinkedHashMap<>();
        for (String code : List.of("PLAYER", "BANKER", "TIE", "PLAYER_PAIR", "BANKER_PAIR", "BIG", "SMALL", "P_DRAGON", "B_DRAGON")) {
            out.put(code, defaultOddsForSelection(code));
        }
        return out;
    }

    private Map<String, BigDecimal> toOddsMap(Map<String, Object> raw) {
        Map<String, BigDecimal> out = defaultOddsMap();
        if (raw == null) return out;
        for (Map.Entry<String, Object> e : raw.entrySet()) {
            BigDecimal v = decimalValue(e.getValue());
            if (v != null && v.signum() > 0) out.put(e.getKey().trim().toUpperCase(Locale.ROOT), v);
        }
        Object nested = raw.get("odds");
        if (nested instanceof Map<?, ?> m) {
            for (Map.Entry<?, ?> e : m.entrySet()) {
                if (e.getKey() == null) continue;
                BigDecimal v = decimalValue(e.getValue());
                if (v != null && v.signum() > 0) out.put(e.getKey().toString().trim().toUpperCase(Locale.ROOT), v);
            }
        }
        return out;
    }

    private BigDecimal decimalValue(Object value) {
        if (value == null) return null;
        if (value instanceof Number n) return BigDecimal.valueOf(n.doubleValue());
        try { return new BigDecimal(value.toString().trim()); } catch (Exception ex) { return null; }
    }

    private BigDecimal oddsForSelection(RoomRuntime runtime, String selectionCode) {
        if (selectionCode == null) return BigDecimal.ONE;
        String code = selectionCode.trim().toUpperCase(Locale.ROOT);
        if (runtime != null && runtime.odds != null && runtime.odds.containsKey(code)) {
            return runtime.odds.get(code);
        }
        return defaultOddsForSelection(code);
    }

    private long multiplyStake(long stake, BigDecimal multiplier) {
        return BigDecimal.valueOf(stake).multiply(multiplier).setScale(0, RoundingMode.DOWN).longValue();
    }

    private void ensureRound(RoomRuntime runtime) {
        if (runtime.currentRoundId != 0L && runtime.phase != Phase.SETTLED) {
            return;
        }
        if (runtime.phase == Phase.SETTLED && runtime.settledAt != null
                && LocalDateTime.now().isBefore(runtime.settledAt.plusSeconds(runtime.settledSeconds))) {
            return;
        }
        openRound(runtime);
    }

    private void openRound(RoomRuntime runtime) {
        GameInfo game = getBaccaratGame();
        if (game == null) {
            throw new IllegalStateException("Game BACCARAT_01 not found");
        }
        if (runtime.shufflePending || runtime.shoe.isEmpty() || runtime.shoe.size() <= runtime.cutCardAt) {
            shuffleShoe(runtime, false);
        }

        // Activate pending configuration only when creating a new round. The existing round
        // never reloads its binding after this point.
        gameConfigActivationService.activateDueForNextRound(GAME_CODE, runtime.roomCode);
        refreshRuleConfig(runtime);

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime closeBetsAt = now.plusSeconds(runtime.bettingSeconds);
        long roundId = repo.createBaccaratRound(
                game.id(), runtime.roomId, now, closeBetsAt, "BETTING", runtime.ruleOddsConfig);
        long roundNo = repo.findRoundNo(roundId);

        runtime.currentRoundId = roundId;
        runtime.currentRoundNo = roundNo;
        runtime.closeBetsAt = closeBetsAt;
        runtime.dealStartedAt = null;
        runtime.dealingUntil = null;
        runtime.settledAt = null;
        runtime.phase = Phase.BETTING;
        runtime.currentOutcome = null;

        repo.insertRoomEvent(runtime.roomId, roundId, "ROUND_OPEN", json(Map.of(
                "roundId", roundId,
                "roundNo", roundNo,
                "closeBetsAt", closeBetsAt.toString(),
                "shoeRemaining", runtime.shoe.size(),
                "dealer", runtime.dealerName
        )));
        repo.insertRoomEvent(runtime.roomId, roundId, "DEALER_CUE", json(Map.of(
                "voiceKey", "invite_bets",
                "voiceText", "Please place your bets",
                "animState", "INVITE_BETS"
        )));
    }

    private void advanceRoom(RoomRuntime runtime) {
        LocalDateTime now = LocalDateTime.now();
        switch (runtime.phase) {
            case BETTING -> {
                if (runtime.closeBetsAt != null && !now.isBefore(runtime.closeBetsAt)) {
                    runtime.phase = Phase.LOCKED;
                    runtime.dealingUntil = now.plusSeconds(runtime.lockedSeconds);
                    repo.updateRoundStatus(runtime.currentRoundId, "CLOSED");
                    repo.insertRoomEvent(runtime.roomId, runtime.currentRoundId, "BETS_LOCKED", json(Map.of(
                            "roundId", runtime.currentRoundId,
                            "roundNo", runtime.currentRoundNo,
                            "at", now.toString()
                    )));
                    repo.insertRoomEvent(runtime.roomId, runtime.currentRoundId, "DEALER_CUE", json(Map.of(
                            "voiceKey", "no_more_bets",
                            "voiceText", "No more bets",
                            "animState", "NO_MORE_BETS"
                    )));
                }
            }
            case LOCKED -> {
                if (runtime.dealingUntil != null && !now.isBefore(runtime.dealingUntil)) {
                    runtime.currentOutcome = dealOutcome(runtime);
                    runtime.phase = Phase.DEALING;
                    runtime.dealStartedAt = now;
                    runtime.dealingUntil = now.plusSeconds(runtime.dealingSeconds);
                    repo.updateRoundStatus(runtime.currentRoundId, "REVEAL");
                    repo.insertRoomEvent(runtime.roomId, runtime.currentRoundId, "DEAL_START", json(Map.of(
                            "playerCards", toCardMaps(runtime.currentOutcome.playerCards()),
                            "bankerCards", toCardMaps(runtime.currentOutcome.bankerCards()),
                            "playerScore", runtime.currentOutcome.playerScore(),
                            "bankerScore", runtime.currentOutcome.bankerScore(),
                            "winner", runtime.currentOutcome.winner(),
                            "natural", runtime.currentOutcome.natural()
                    )));
                    repo.insertRoomEvent(runtime.roomId, runtime.currentRoundId, "CARD_REVEAL", json(Map.of(
                            "playerVisibleCount", 2,
                            "bankerVisibleCount", 2,
                            "natural", runtime.currentOutcome.natural()
                    )));
                    repo.insertRoomEvent(runtime.roomId, runtime.currentRoundId, "DEALER_CUE", json(Map.of(
                            "voiceKey", "dealing_start",
                            "voiceText", "Dealing cards",
                            "animState", "DEALING"
                    )));
                }
            }
            case DEALING -> {
                if (runtime.dealingUntil != null && !now.isBefore(runtime.dealingUntil)) {
                    settleRound(runtime);
                }
            }
            case SETTLED -> {
                // next tick will open a new round
            }
        }
    }

    private BaccaratOutcome dealOutcome(RoomRuntime runtime) {
        String seed = UUID.randomUUID() + ":" + runtime.roomCode + ":" + runtime.currentRoundNo;
        List<Card> player = new ArrayList<>();
        List<Card> banker = new ArrayList<>();

        player.add(draw(runtime));
        banker.add(draw(runtime));
        player.add(draw(runtime));
        banker.add(draw(runtime));

        int playerScore = score(player);
        int bankerScore = score(banker);
        boolean natural = playerScore >= 8 || bankerScore >= 8;

        Card playerThird = null;
        if (!natural && playerScore <= 5) {
            playerThird = draw(runtime);
            player.add(playerThird);
            playerScore = score(player);
        }

        if (!natural && bankerDraws(score(List.of(banker.get(0), banker.get(1))), playerThird)) {
            banker.add(draw(runtime));
        }

        playerScore = score(player);
        bankerScore = score(banker);
        String winner = playerScore > bankerScore ? "PLAYER" : playerScore < bankerScore ? "BANKER" : "TIE";
        boolean playerPair = isPair(player);
        boolean bankerPair = isPair(banker);
        String hash = sha256(seed + ":" + player + ":" + banker + ":" + winner);

        if (runtime.shoe.size() <= runtime.cutCardAt) {
            runtime.shufflePending = true;
        }

        return new BaccaratOutcome(
                List.copyOf(player),
                List.copyOf(banker),
                playerScore,
                bankerScore,
                winner,
                playerPair,
                bankerPair,
                player.size() + banker.size(),
                natural,
                seed,
                hash
        );
    }

    private void settleRound(RoomRuntime runtime) {
        BaccaratOutcome outcome = runtime.currentOutcome;
        if (outcome == null) {
            runtime.phase = Phase.SETTLED;
            runtime.settledAt = LocalDateTime.now();
            return;
        }

        List<GameJdbcRepository.PendingBetItemRow> items = repo.findPendingBetItems(runtime.currentRoundId);
        Map<Long, Long> betCredits = new HashMap<>();
        Map<Long, Set<Long>> betUsers = new HashMap<>();
        for (GameJdbcRepository.PendingBetItemRow item : items) {
            long payout = payoutFor(runtime, item.selectionCode(), item.stake(), outcome);
            String resultStatus = payout > 0 ? (isPush(item.selectionCode(), outcome) ? "VOID" : "WIN") : "LOSE";
            repo.applyBetItemSettlement(item.itemId(), payout, resultStatus);
            betCredits.merge(item.betId(), payout, Long::sum);
            betUsers.computeIfAbsent(item.betId(), k -> new HashSet<>()).add(item.userId());
        }

        for (Map.Entry<Long, Long> entry : betCredits.entrySet()) {
            long betId = entry.getKey();
            long credit = entry.getValue();
            Long userId = betUsers.getOrDefault(betId, Set.of()).stream().findFirst().orElse(null);
            if (credit > 0 && userId != null) {
                long walletId = walletService.ensureWallet(userId);
                walletService.credit(walletId, "BACCARAT_WIN", credit, "ROUND", runtime.currentRoundId, "BAC_WIN_" + betId);
            }
            repo.markBetSettled(betId);
        }

        LocalDateTime settledAt = LocalDateTime.now();
        Map<String, Object> outcomeJsonMap = new LinkedHashMap<>();
        outcomeJsonMap.put("game", GAME_CODE);
        outcomeJsonMap.put("roomCode", runtime.roomCode);
        outcomeJsonMap.put("roundId", runtime.currentRoundId);
        outcomeJsonMap.put("roundNo", runtime.currentRoundNo);
        outcomeJsonMap.put("winner", outcome.winner());
        outcomeJsonMap.put("winnerLabel", winnerLabel(outcome.winner()));
        outcomeJsonMap.put("playerScore", outcome.playerScore());
        outcomeJsonMap.put("bankerScore", outcome.bankerScore());
        outcomeJsonMap.put("playerPair", outcome.playerPair());
        outcomeJsonMap.put("bankerPair", outcome.bankerPair());
        outcomeJsonMap.put("totalCards", outcome.totalCards());
        outcomeJsonMap.put("natural", outcome.natural());
        outcomeJsonMap.put("playerCards", toCardMaps(outcome.playerCards()));
        outcomeJsonMap.put("bankerCards", toCardMaps(outcome.bankerCards()));
        outcomeJsonMap.put("seed", outcome.seed());
        outcomeJsonMap.put("hash", outcome.hash());
        outcomeJsonMap.put("settledAt", settledAt.toString());

        String outcomeJson = json(outcomeJsonMap);
        repo.updateRoundStatusAndOutcome(runtime.currentRoundId, "SETTLED", settledAt, outcomeJson);
        repo.insertGameResult(runtime.currentRoundId, outcome.hash(), outcome.seed());
        repo.insertRoomEvent(runtime.roomId, runtime.currentRoundId, "ROUND_SETTLED", outcomeJson);
        repo.insertRoomEvent(runtime.roomId, runtime.currentRoundId, "ROUND_RESULT", json(Map.of(
                "winner", outcome.winner(),
                "winnerLabel", winnerLabel(outcome.winner()),
                "playerScore", outcome.playerScore(),
                "bankerScore", outcome.bankerScore(),
                "winningSelections", winningSelections(outcome)
        )));
        repo.insertRoomEvent(runtime.roomId, runtime.currentRoundId, "DEALER_CUE", json(Map.of(
                "voiceKey", "result_" + outcome.winner().toLowerCase(Locale.ROOT),
                "voiceText", resultVoiceAnnouncement(outcome),
                "animState", "RESULT"
        )));

        queueLeaderboardRefresh();
        runtime.phase = Phase.SETTLED;
        runtime.settledAt = settledAt;
    }

    private List<BetChip> normalizeBets(RoomRuntime runtime, List<BetChip> chips) {
        Map<String, Long> grouped = new LinkedHashMap<>();
        for (BetChip chip : chips) {
            if (chip == null || chip.selectionCode() == null || chip.selectionCode().isBlank()) {
                continue;
            }
            String code = chip.selectionCode().trim().toUpperCase(Locale.ROOT);
            validateSelection(runtime, code);
            grouped.merge(code, Math.max(0L, chip.amount()), Long::sum);
        }
        List<BetChip> normalized = grouped.entrySet().stream()
                .map(e -> new BetChip(e.getKey(), e.getValue()))
                .toList();
        long mainSelectionCount = normalized.stream()
                .map(BetChip::selectionCode)
                .filter(MAIN_SELECTIONS::contains)
                .count();
        if (mainSelectionCount > 1L) {
            throw new IllegalArgumentException(
                    "Only one main selection may be chosen per round: Player, Banker, or Tie.");
        }
        return normalized;
    }

    private String mainSelectionFrom(List<BetChip> chips) {
        if (chips == null) return null;
        return chips.stream()
                .map(BetChip::selectionCode)
                .filter(MAIN_SELECTIONS::contains)
                .findFirst()
                .orElse(null);
    }

    private String findLockedMainSelection(long roundId, long userId) {
        for (String code : repo.findUserSelectionCodes(roundId, userId)) {
            if (MAIN_SELECTIONS.contains(code)) {
                return code;
            }
        }
        return null;
    }

    private void validateSelection(RoomRuntime runtime, String code) {
        if (!(MAIN_SELECTIONS.contains(code) || PAIR_SELECTIONS.contains(code)
                || SIZE_SELECTIONS.contains(code) || DRAGON_SELECTIONS.contains(code))) {
            throw new IllegalArgumentException("Unsupported betting selection: " + code);
        }
        if (PAIR_SELECTIONS.contains(code) && !runtime.enablePairBets) {
            throw new IllegalArgumentException("Pair bets are disabled by the rules for this round.");
        }
        if (SIZE_SELECTIONS.contains(code) && !runtime.enableSizeBets) {
            throw new IllegalArgumentException("Big/Small bets are disabled by the rules for this round.");
        }
        if (DRAGON_SELECTIONS.contains(code) && !runtime.enableDragonBets) {
            throw new IllegalArgumentException("Dragon bets are disabled by the rules for this round.");
        }
    }

    private void queueLeaderboardRefresh() {
        if (!leaderboardRefreshQueued.compareAndSet(false, true)) {
            return;
        }
        leaderboardExecutor.execute(() -> {
            try {
                leaderBoardService.rebuildDailyLeaderboardByPayout(GAME_CODE);
            } catch (RuntimeException ignored) {
                // Return the Baccarat result without waiting for leaderboard aggregation.
            } finally {
                leaderboardRefreshQueued.set(false);
            }
        });
    }

    @PreDestroy
    public void shutdownLeaderboardExecutor() {
        leaderboardExecutor.shutdownNow();
    }

    private long payoutFor(RoomRuntime runtime, String selectionCode, long stake, BaccaratOutcome outcome) {
        String code = selectionCode.toUpperCase(Locale.ROOT);
        return switch (code) {
            case "PLAYER" -> "PLAYER".equals(outcome.winner()) ? multiplyStake(stake, oddsForSelection(runtime, "PLAYER")) : "TIE".equals(outcome.winner()) ? stake : 0L;
            case "BANKER" -> "BANKER".equals(outcome.winner())
                    ? multiplyStake(stake, oddsForSelection(runtime, "BANKER"))
                    : "TIE".equals(outcome.winner()) ? stake : 0L;
            case "TIE" -> "TIE".equals(outcome.winner()) ? multiplyStake(stake, oddsForSelection(runtime, "TIE")) : 0L;
            case "PLAYER_PAIR" -> outcome.playerPair() ? multiplyStake(stake, oddsForSelection(runtime, "PLAYER_PAIR")) : 0L;
            case "BANKER_PAIR" -> outcome.bankerPair() ? multiplyStake(stake, oddsForSelection(runtime, "BANKER_PAIR")) : 0L;
            case "BIG" -> outcome.totalCards() >= 5
                    ? multiplyStake(stake, oddsForSelection(runtime, "BIG"))
                    : 0L;
            case "SMALL" -> outcome.totalCards() == 4
                    ? multiplyStake(stake, oddsForSelection(runtime, "SMALL"))
                    : 0L;
            case "P_DRAGON" -> dragonBonusPayout(stake, "PLAYER", outcome);
            case "B_DRAGON" -> dragonBonusPayout(stake, "BANKER", outcome);
            default -> 0L;
        };
    }

    private boolean isPush(String selectionCode, BaccaratOutcome outcome) {
        String code = selectionCode.toUpperCase(Locale.ROOT);
        return ("PLAYER".equals(code) || "BANKER".equals(code)) && "TIE".equals(outcome.winner());
    }

    private long dragonBonusPayout(long stake, String side, BaccaratOutcome outcome) {
        if (!side.equals(outcome.winner())) {
            return 0L;
        }
        int sideScore = "PLAYER".equals(side) ? outcome.playerScore() : outcome.bankerScore();
        int otherScore = "PLAYER".equals(side) ? outcome.bankerScore() : outcome.playerScore();
        int margin = sideScore - otherScore;
        BigDecimal multiple;
        if (outcome.natural()) {
            multiple = new BigDecimal("2.00");
        } else {
            multiple = switch (margin) {
                case 4 -> new BigDecimal("2.00");
                case 5 -> new BigDecimal("3.00");
                case 6 -> new BigDecimal("5.00");
                case 7 -> new BigDecimal("7.00");
                case 8 -> new BigDecimal("11.00");
                case 9 -> new BigDecimal("31.00");
                default -> BigDecimal.ZERO;
            };
        }
        if (multiple.signum() <= 0) {
            return 0L;
        }
        return BigDecimal.valueOf(stake).multiply(multiple).setScale(0, RoundingMode.DOWN).longValue();
    }

    private String betTypeCode(String selectionCode) {
        if (MAIN_SELECTIONS.contains(selectionCode)) return "MAIN";
        if (PAIR_SELECTIONS.contains(selectionCode)) return "PAIR";
        if (SIZE_SELECTIONS.contains(selectionCode)) return "SIZE";
        if (DRAGON_SELECTIONS.contains(selectionCode)) return "DRAGON";
        return "MAIN";
    }

    private BigDecimal defaultOddsForSelection(String selectionCode) {
        return switch (selectionCode) {
            case "PLAYER" -> new BigDecimal("2.000000");
            case "BANKER" -> new BigDecimal("1.950000");
            case "TIE" -> new BigDecimal("9.000000");
            case "PLAYER_PAIR", "BANKER_PAIR" -> new BigDecimal("12.000000");
            case "BIG" -> new BigDecimal("1.540000");
            case "SMALL" -> new BigDecimal("2.500000");
            case "P_DRAGON", "B_DRAGON" -> new BigDecimal("31.000000");
            default -> BigDecimal.ONE;
        };
    }


    private TableSummary toBasicSummary(RoomRuntime runtime) {
        boolean roomFull = false;
        boolean active = "ACTIVE".equalsIgnoreCase(runtime.status);
        return new TableSummary(
                runtime.roomCode,
                runtime.roomName,
                runtime.dealerName,
                runtime.effectiveMinBet,
                runtime.effectiveMaxBet,
                runtime.maxPlayers,
                runtime.status,
                roomFull,
                active,
                runtime.phase.name(),
                runtime.currentRoundNo,
                secondsLeft(runtime),
                "--",
                runtime.shoe.size(),
                runtime.shufflePending,
                0L,
                0,
                List.of(),
                0,
                0,
                0,
                runtime.rulePayload
        );
    }

    private TableSummary toSummary(RoomRuntime runtime, RoomState snapshot) {
        List<String> previewRoad = new ArrayList<>();
        int playerWins = 0;
        int bankerWins = 0;
        int tieWins = 0;
        for (Map<String, Object> item : snapshot.beadRoad()) {
            String winner = Objects.toString(item.get("winner"), "").trim().toUpperCase(Locale.ROOT);
            if (winner.isEmpty()) continue;
            previewRoad.add(winner);
            if ("PLAYER".equals(winner)) playerWins++;
            else if ("BANKER".equals(winner)) bankerWins++;
            else if ("TIE".equals(winner)) tieWins++;
        }
        String lastWinner = previewRoad.isEmpty() ? "--" : previewRoad.get(previewRoad.size() - 1);
        return new TableSummary(
                runtime.roomCode,
                runtime.roomName,
                runtime.dealerName,
                runtime.effectiveMinBet,
                runtime.effectiveMaxBet,
                runtime.maxPlayers,
                runtime.status,
                runtime.maxPlayers > 0 && snapshot.totalPlayers() >= runtime.maxPlayers,
                "ACTIVE".equalsIgnoreCase(runtime.status)
                        && !(runtime.maxPlayers > 0 && snapshot.totalPlayers() >= runtime.maxPlayers),
                snapshot.phase(),
                snapshot.roundNo(),
                snapshot.countdownSeconds(),
                lastWinner,
                snapshot.shoeRemaining(),
                snapshot.shufflePending(),
                snapshot.totalBetAmount(),
                snapshot.totalPlayers(),
                previewRoad,
                playerWins,
                bankerWins,
                tieWins,
                snapshot.ruleConfig()
        );
    }

    private TableSummary toSummary(RoomRuntime runtime, Map<String, Long> totals, int totalPlayers) {
        LocalDateTime lastShuffleAt = repo.findLastShuffleAt(runtime.roomId);
        List<GameJdbcRepository.RoundOutcomeRow> history = filterHistorySince(repo.findRecentSettledOutcomes(runtime.roomId, 80), lastShuffleAt);
        String lastWinner = history.isEmpty() ? "--" : parseWinner(history.get(0).outcomeJson());
        List<GameJdbcRepository.RoundOutcomeRow> reversed = new ArrayList<>(history);
        Collections.reverse(reversed);
        List<String> previewRoad = new ArrayList<>();
        int playerWins = 0;
        int bankerWins = 0;
        int tieWins = 0;
        for (GameJdbcRepository.RoundOutcomeRow row : reversed) {
            String winner = parseWinner(row.outcomeJson());
            previewRoad.add(winner);
            if ("PLAYER".equals(winner)) playerWins++;
            else if ("BANKER".equals(winner)) bankerWins++;
            else if ("TIE".equals(winner)) tieWins++;
        }
        long totalBetAmount = totals.values().stream().mapToLong(Long::longValue).sum();
        return new TableSummary(
                runtime.roomCode,
                runtime.roomName,
                runtime.dealerName,
                runtime.effectiveMinBet,
                runtime.effectiveMaxBet,
                runtime.maxPlayers,
                runtime.status,
                runtime.maxPlayers > 0 && totalPlayers >= runtime.maxPlayers,
                "ACTIVE".equalsIgnoreCase(runtime.status) && !(runtime.maxPlayers > 0 && totalPlayers >= runtime.maxPlayers),
                runtime.phase.name(),
                runtime.currentRoundNo,
                secondsLeft(runtime),
                lastWinner,
                runtime.shoe.size(),
                runtime.shufflePending,
                totalBetAmount,
                totalPlayers,
                previewRoad,
                playerWins,
                bankerWins,
                tieWins,
                runtime.rulePayload
        );
    }

    private int dealingStep(RoomRuntime runtime) {
        if (runtime.phase != Phase.DEALING || runtime.dealStartedAt == null) {
            return 0;
        }
        long elapsedMs = Math.max(0L,
                Duration.between(runtime.dealStartedAt, LocalDateTime.now()).toMillis());
        return (int) Math.min(8L, (elapsedMs / 700L) + 1L);
    }

    private int visibleCardCount(RoomRuntime runtime, boolean playerSide) {
        BaccaratOutcome outcome = runtime.currentOutcome;
        if (outcome == null) return 0;
        int total = playerSide ? outcome.playerCards().size() : outcome.bankerCards().size();
        if (runtime.phase == Phase.SETTLED) {
            return total;
        }
        int step = dealingStep(runtime);
        if (step <= 0) {
            return 0;
        }

        int p = 0;
        int b = 0;
        if (step >= 1) p = Math.min(1, outcome.playerCards().size());
        if (step >= 2) b = Math.min(1, outcome.bankerCards().size());
        if (step >= 3) p = Math.min(2, outcome.playerCards().size());
        if (step >= 4) b = Math.min(2, outcome.bankerCards().size());

        // Step 5 is reserved for checking the third-card drawing rule.
        if (step >= 6) {
            if (outcome.playerCards().size() > 2) {
                p = 3;
            } else if (outcome.bankerCards().size() > 2) {
                b = 3;
            }
        }
        if (step >= 7 && outcome.playerCards().size() > 2
                && outcome.bankerCards().size() > 2) {
            b = 3;
        }
        if (step >= 8) {
            p = outcome.playerCards().size();
            b = outcome.bankerCards().size();
        }
        return playerSide ? p : b;
    }

    private List<String> winningSelections(BaccaratOutcome outcome) {
        List<String> out = new ArrayList<>();
        if (outcome == null) return out;
        out.add(outcome.winner());
        if (outcome.playerPair()) out.add("PLAYER_PAIR");
        if (outcome.bankerPair()) out.add("BANKER_PAIR");
        if (outcome.totalCards() == 4) out.add("SMALL");
        if (outcome.totalCards() >= 5) out.add("BIG");
        if (dragonBonusPayout(1L, "PLAYER", outcome) > 0) out.add("P_DRAGON");
        if (dragonBonusPayout(1L, "BANKER", outcome) > 0) out.add("B_DRAGON");
        return out;
    }

    private String dealerMood(RoomRuntime runtime, BaccaratOutcome outcome) {
        return switch (runtime.phase) {
            case BETTING -> secondsLeft(runtime) <= 5 ? "warning" : "invite";
            case LOCKED -> "locked";
            case DEALING -> "dealing";
            case SETTLED -> {
                if (outcome == null) yield "settled";
                yield switch (outcome.winner()) {
                    case "PLAYER" -> "player-win";
                    case "BANKER" -> "banker-win";
                    case "TIE" -> "tie";
                    default -> "settled";
                };
            }
        };
    }

    private String dealerAnimState(RoomRuntime runtime, BaccaratOutcome outcome) {
        return switch (runtime.phase) {
            case BETTING -> isShoeShuffling(runtime) ? "SHUFFLING" : secondsLeft(runtime) <= 5 ? "LAST_CALL" : "INVITE_BETS";
            case LOCKED -> "NO_MORE_BETS";
            case DEALING -> {
                if (outcome == null) yield "DEALING";
                int pv = visibleCardCount(runtime, true);
                int bv = visibleCardCount(runtime, false);
                if (pv + bv <= 1) yield "DEALING";
                if (pv == 2 && bv == 2 && !outcome.natural()) yield "CHECK_THIRD_CARD";
                yield "REVEALING";
            }
            case SETTLED -> "RESULT";
        };
    }

    private String dealerVoiceKey(RoomRuntime runtime, BaccaratOutcome outcome) {
        return switch (runtime.phase) {
            case BETTING -> isShoeShuffling(runtime) ? "shuffle_shoe" : secondsLeft(runtime) <= 5 ? "last_call" : "invite_bets";
            case LOCKED -> "no_more_bets";
            case DEALING -> {
                if (outcome == null) yield "dealing_start";
                int step = dealingStep(runtime);
                if (step <= 1) yield "first_card_player";
                if (step == 2) yield "first_card_banker";
                if (step == 3) yield "second_card_player";
                if (step == 4) yield outcome.natural() ? "natural" : "second_card_banker";
                if (outcome.natural()) yield "natural";
                if (step == 5) yield "check_third_card";
                if (step == 6) {
                    if (outcome.playerCards().size() > 2) yield "player_third_card";
                    if (outcome.bankerCards().size() > 2) yield "banker_third_card";
                    yield "reveal_result";
                }
                if (step == 7 && outcome.playerCards().size() > 2
                        && outcome.bankerCards().size() > 2) {
                    yield "banker_third_card";
                }
                yield "reveal_result";
            }
            case SETTLED -> outcome == null ? "settled" : "result_" + outcome.winner().toLowerCase(Locale.ROOT);
        };
    }

    private String dealerVoiceText(RoomRuntime runtime, BaccaratOutcome outcome) {
        // Only announce the final round result. Do not speak while opening bets, locking bets, or revealing individual cards.
        return runtime.phase == Phase.SETTLED ? resultVoiceAnnouncement(outcome) : "";
    }

    private long speechDuration(String text) {
        return Math.max(650L, Math.min(2200L, Objects.toString(text, "").length() * 42L + 320L));
    }

    private String buildAnnouncement(RoomRuntime runtime, BaccaratOutcome outcome, int totalPlayers, long totalBetAmount) {
        return switch (runtime.phase) {
            case BETTING -> isShoeShuffling(runtime)
                    ? "The dealer is shuffling a new shoe"
                    : secondsLeft(runtime) <= 5
                    ? "Place your bets • " + secondsLeft(runtime) + " seconds remaining"
                    : "Please place your bets • " + totalPlayers + " players • table total " + totalBetAmount;
            case LOCKED -> "No more bets • betting locked";
            case DEALING -> dealingAnnouncement(runtime, outcome);
            case SETTLED -> outcome == null
                    ? "Round settled"
                    : settleAnnouncement(outcome, totalPlayers, totalBetAmount);
        };
    }

    private String dealingAnnouncement(RoomRuntime runtime, BaccaratOutcome outcome) {
        // Do not display or announce individual card names; the animation shows the dealing process.
        return "Dealing cards";
    }

    private String resultVoiceAnnouncement(BaccaratOutcome outcome) {
        if (outcome == null) return "";
        if ("TIE".equals(outcome.winner())) {
            return "Tie, " + outcome.playerScore() + " points";
        }
        int winScore = "PLAYER".equals(outcome.winner()) ? outcome.playerScore() : outcome.bankerScore();
        return winnerLabel(outcome.winner()) + " wins, " + winScore + " points";
    }

    private String settleAnnouncement(BaccaratOutcome outcome, int totalPlayers, long totalBetAmount) {
        if (outcome == null) return "Round settled";
        if ("TIE".equals(outcome.winner())) {
            return "Tie " + outcome.playerScore() + " - " + outcome.bankerScore()
                    + " • " + totalPlayers + " players • total bet " + totalBetAmount;
        }
        int winScore = "PLAYER".equals(outcome.winner()) ? outcome.playerScore() : outcome.bankerScore();
        int loseScore = "PLAYER".equals(outcome.winner()) ? outcome.bankerScore() : outcome.playerScore();
        return winnerLabel(outcome.winner()) + " wins " + winScore + " - " + loseScore
                + (outcome.natural() ? " • Natural" : "")
                + " • table total " + totalBetAmount;
    }

    private List<Map<String, Object>> buildBeadRoad(List<GameJdbcRepository.RoundOutcomeRow> rows) {
        List<Map<String, Object>> out = new ArrayList<>();
        List<GameJdbcRepository.RoundOutcomeRow> reversed = new ArrayList<>(rows);
        Collections.reverse(reversed);
        for (GameJdbcRepository.RoundOutcomeRow row : reversed) {
            String winner = parseWinner(row.outcomeJson());
            out.add(Map.of(
                    "winner", winner,
                    "label", winnerLabel(winner),
                    "roundNo", row.roundNo()
            ));
        }
        return out;
    }

    private List<String> buildWinnerSequence(List<GameJdbcRepository.RoundOutcomeRow> rows) {
        List<BigRoadEntry> entries = buildBigRoadEntries(rows);
        return entries.stream()
                .map(BigRoadEntry::winner)
                .filter(winner -> "PLAYER".equals(winner) || "BANKER".equals(winner))
                .collect(Collectors.toList());
    }

    private List<BigRoadEntry> buildBigRoadEntries(List<GameJdbcRepository.RoundOutcomeRow> rows) {
        List<GameJdbcRepository.RoundOutcomeRow> reversed = new ArrayList<>(rows);
        Collections.reverse(reversed);
        List<BigRoadEntry> entries = new ArrayList<>();
        int pendingLeadingTies = 0;
        for (GameJdbcRepository.RoundOutcomeRow row : reversed) {
            String winner = parseWinner(row.outcomeJson());
            if ("TIE".equals(winner)) {
                if (!entries.isEmpty()) {
                    BigRoadEntry prev = entries.get(entries.size() - 1);
                    entries.set(entries.size() - 1, new BigRoadEntry(prev.winner(), prev.tieCount() + 1));
                } else {
                    pendingLeadingTies++;
                }
                continue;
            }
            if (!"PLAYER".equals(winner) && !"BANKER".equals(winner)) {
                continue;
            }
            int tieCount = 0;
            if (entries.isEmpty() && pendingLeadingTies > 0) {
                tieCount = pendingLeadingTies;
                pendingLeadingTies = 0;
            }
            entries.add(new BigRoadEntry(winner, tieCount));
        }
        return entries;
    }

    private List<List<BigRoadEntry>> buildBigRoadColumns(List<BigRoadEntry> entries) {
        List<List<BigRoadEntry>> columns = new ArrayList<>();
        String prev = null;
        for (BigRoadEntry entry : entries) {
            if (!Objects.equals(entry.winner(), prev)) {
                columns.add(new ArrayList<>());
            }
            columns.get(columns.size() - 1).add(entry);
            prev = entry.winner();
        }
        return columns;
    }

    private List<List<String>> buildColumns(List<String> sequence) {
        List<List<String>> columns = new ArrayList<>();
        String prev = null;
        for (String value : sequence) {
            if (!Objects.equals(value, prev)) {
                columns.add(new ArrayList<>());
            }
            columns.get(columns.size() - 1).add(value);
            prev = value;
        }
        return columns;
    }

    private List<LogicalCell> buildLogicalCells(List<List<BigRoadEntry>> columns) {
        List<LogicalCell> cells = new ArrayList<>();
        Set<String> occupied = new HashSet<>();
        for (int col = 0; col < columns.size(); col++) {
            List<BigRoadEntry> streak = columns.get(col);
            for (int row = 0; row < streak.size(); row++) {
                int placeCol = col;
                int placeRow = Math.min(row, 5);
                while (occupied.contains(placeCol + ":" + placeRow)) {
                    placeCol++;
                }
                occupied.add(placeCol + ":" + placeRow);
                cells.add(new LogicalCell(placeCol, placeRow, streak.get(row)));
            }
        }
        return cells;
    }

    private List<Map<String, Object>> buildBigRoad(List<GameJdbcRepository.RoundOutcomeRow> rows) {
        List<Map<String, Object>> out = new ArrayList<>();
        List<BigRoadEntry> entries = buildBigRoadEntries(rows);
        List<List<BigRoadEntry>> columns = buildBigRoadColumns(entries);
        for (LogicalCell cell : buildLogicalCells(columns)) {
            out.add(Map.of(
                    "col", cell.col(),
                    "row", cell.row(),
                    "winner", cell.entry().winner(),
                    "tieCount", cell.entry().tieCount(),
                    "label", winnerLabel(cell.entry().winner())
            ));
        }
        return out;
    }

    private List<Map<String, Object>> buildDerivedRoad(List<List<String>> winnerColumns, int offset, String label) {
        List<String> colorSequence = new ArrayList<>();
        int refDistance = offset + 1;

        for (int col = 0; col < winnerColumns.size(); col++) {
            List<String> streak = winnerColumns.get(col);
            for (int row = 0; row < streak.size(); row++) {
                if (col < refDistance) {
                    continue;
                }

                int refCol = col - refDistance;
                String color;

                if (row == 0) {
                    int prevLen = winnerColumns.get(col - 1).size();
                    int refLen = winnerColumns.get(refCol).size();
                    color = (prevLen == refLen) ? "RED" : "BLUE";
                } else {
                    int refLen = winnerColumns.get(refCol).size();
                    color = (refLen >= row + 1) ? "RED" : "BLUE";
                }

                colorSequence.add(color);
            }
        }

        List<List<String>> colorColumns = buildColumns(colorSequence);
        List<Map<String, Object>> out = new ArrayList<>();
        Set<String> occupied = new HashSet<>();

        for (int col = 0; col < colorColumns.size(); col++) {
            List<String> streak = colorColumns.get(col);

            for (int row = 0; row < streak.size(); row++) {
                int placeCol = col;
                int placeRow = Math.min(row, 5);

                while (occupied.contains(placeCol + ":" + placeRow)) {
                    placeCol++;
                }

                occupied.add(placeCol + ":" + placeRow);

                String color = streak.get(row);
                out.add(Map.of(
                        "col", placeCol,
                        "row", placeRow,
                        "color", color,
                        "label", label + " • " + color
                ));
            }
        }

        return out;
    }

    private List<GameJdbcRepository.RoundOutcomeRow> filterHistorySince(List<GameJdbcRepository.RoundOutcomeRow> rows, LocalDateTime lastShuffleAt) {
        if (rows == null || rows.isEmpty() || lastShuffleAt == null) {
            return rows == null ? List.of() : rows;
        }
        return rows.stream()
                .filter(r -> r != null && r.settledAt() != null && !r.settledAt().isBefore(lastShuffleAt))
                .toList();
    }

    private boolean isShoeShuffling(RoomRuntime runtime) {
        return runtime != null && runtime.shuffleFxUntil != null && LocalDateTime.now().isBefore(runtime.shuffleFxUntil);
    }

    private String parseWinner(String outcomeJson) {
        if (outcomeJson == null || outcomeJson.isBlank()) return "--";
        try {
            Map<String, Object> map = mapper.readValue(outcomeJson, new TypeReference<Map<String, Object>>() {});
            Object winner = map.get("winner");
            return winner == null ? "--" : winner.toString();
        } catch (Exception ex) {
            return "--";
        }
    }

    private List<Map<String, Object>> toCardMaps(List<Card> cards) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Card card : cards) {
            out.add(Map.of(
                    "rank", card.rank(),
                    "suit", card.suit(),
                    "point", card.point(),
                    "label", card.rank() + card.suit()
            ));
        }
        return out;
    }

    private int secondsLeft(RoomRuntime runtime) {
        LocalDateTime now = LocalDateTime.now();
        return switch (runtime.phase) {
            case BETTING -> runtime.closeBetsAt == null ? 0 : Math.max(0, (int) Duration.between(now, runtime.closeBetsAt).getSeconds());
            case LOCKED -> runtime.dealingUntil == null ? 0 : Math.max(0, (int) Duration.between(now, runtime.dealingUntil).getSeconds());
            case DEALING -> runtime.dealingUntil == null ? 0 : Math.max(0, (int) Duration.between(now, runtime.dealingUntil).getSeconds());
            case SETTLED -> runtime.settledAt == null ? 0 : Math.max(0, (int) Duration.between(now, runtime.settledAt.plusSeconds(runtime.settledSeconds)).getSeconds());
        };
    }

    private void shuffleShoe(RoomRuntime runtime, boolean firstBoot) {
        runtime.shoe.clear();
        List<Card> deck = new ArrayList<>();
        String[] suits = {"♠", "♥", "♦", "♣"};
        String[] ranks = {"A", "2", "3", "4", "5", "6", "7", "8", "9", "10", "J", "Q", "K"};
        for (int d = 0; d < SHOE_DECKS; d++) {
            for (String suit : suits) {
                for (String rank : ranks) {
                    deck.add(new Card(rank, suit, baccaratPoint(rank)));
                }
            }
        }
        Collections.shuffle(deck);
        runtime.shoe.addAll(deck);
        Card burnCard = runtime.shoe.pollFirst();
        int burnValue = burnCard == null ? 1 : Math.max(1, burnPoint(burnCard));
        for (int i = 0; i < burnValue && !runtime.shoe.isEmpty(); i++) {
            runtime.shoe.pollFirst();
        }
        runtime.cutCardAt = ThreadLocalRandom.current().nextInt(56, 79);
        runtime.shufflePending = false;
        runtime.shuffleFxUntil = firstBoot ? null : LocalDateTime.now().plusSeconds(4);
        if (!firstBoot) {
            repo.insertRoomEvent(runtime.roomId, null, "SHOE_SHUFFLED", json(Map.of(
                    "shoeRemaining", runtime.shoe.size(),
                    "cutCardAt", runtime.cutCardAt,
                    "burnCard", burnCard == null ? "--" : burnCard.rank() + burnCard.suit(),
                    "burnCount", burnValue
            )));
            repo.insertRoomEvent(runtime.roomId, null, "DEALER_CUE", json(Map.of(
                    "voiceKey", "shuffle_shoe",
                    "voiceText", "The dealer is shuffling a new shoe",
                    "animState", "SHUFFLING"
            )));
        }
    }

    private Card draw(RoomRuntime runtime) {
        Card card = runtime.shoe.pollFirst();
        if (card == null) {
            shuffleShoe(runtime, false);
            card = runtime.shoe.pollFirst();
        }
        return card;
    }

    private boolean bankerDraws(int bankerScore, Card playerThird) {
        if (playerThird == null) {
            return bankerScore <= 5;
        }
        int point = playerThird.point();
        return switch (bankerScore) {
            case 0, 1, 2 -> true;
            case 3 -> point != 8;
            case 4 -> point >= 2 && point <= 7;
            case 5 -> point >= 4 && point <= 7;
            case 6 -> point == 6 || point == 7;
            default -> false;
        };
    }

    private boolean isPair(List<Card> cards) {
        return cards.size() >= 2 && cards.get(0).rank().equals(cards.get(1).rank());
    }

    private int score(List<Card> cards) {
        int total = cards.stream().mapToInt(Card::point).sum();
        return total % 10;
    }

    private int burnPoint(Card card) {
        return card.point() == 0 ? 10 : card.point();
    }

    private int baccaratPoint(String rank) {
        return switch (rank) {
            case "A" -> 1;
            case "2" -> 2;
            case "3" -> 3;
            case "4" -> 4;
            case "5" -> 5;
            case "6" -> 6;
            case "7" -> 7;
            case "8" -> 8;
            case "9" -> 9;
            default -> 0;
        };
    }

    private String winnerLabel(String winner) {
        return switch (Objects.toString(winner, "")) {
            case "PLAYER" -> "Player";
            case "BANKER" -> "Banker";
            case "TIE" -> "Tie";
            default -> "--";
        };
    }

    private RoomRuntime getRuntime(String roomCode) {
        loadRooms();
        RoomRuntime runtime = runtimes.get(roomCode);
        if (runtime == null) {
            throw new IllegalArgumentException("Table not found: " + roomCode);
        }
        return runtime;
    }

    private GameInfo getBaccaratGame() {
        if (baccaratGame == null) {
            baccaratGame = gameCatalogService.findByCode(GAME_CODE);
        }
        return baccaratGame;
    }
    private static String normalizeStatus(String status) {
        if (status == null || status.isBlank()) {
            return "ACTIVE";
        }
        return status.trim().toUpperCase(Locale.ROOT);
    }
    
    private String dealerNameFor(int idx, String roomCode) {
        List<String> names = List.of("Karen", "Lina", "Airi", "Mila", "Yuna", "Bella", "Nana", "Sora");
        int seed = Math.floorMod(Objects.hash(roomCode, idx), names.size());
        return names.get(seed);
    }

    private String json(Object value) {
        try {
            return mapper.writeValueAsString(value);
        } catch (Exception e) {
            return "{}";
        }
    }

    private String sha256(String raw) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest(raw.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : bytes) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception ex) {
            return UUID.randomUUID().toString().replace("-", "");
        }
    }
}