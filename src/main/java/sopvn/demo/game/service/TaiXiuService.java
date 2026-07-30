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
import java.util.stream.Collectors;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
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
import java.util.concurrent.atomic.AtomicBoolean;

@Service
public class TaiXiuService {

    private static final String GAME_CODE = "TAIXIU_01";
    private static final int BETTING_SECONDS = 10;
    private static final int REVEAL_SECONDS = 5;
    private static final int SETTLED_SECONDS = 3;
    private static final BigDecimal MAIN_ODDS = new BigDecimal("1.985");
    private static final Set<String> SELECTIONS = Set.of("TAI", "XIU");
    private static final long ROOM_RELOAD_INTERVAL_MS = 5_000L;
    private static final long LOBBY_BROADCAST_INTERVAL_MS = 1_000L;
    private static final long ROUND_STATS_CACHE_MS = 350L;
    private static final long HISTORY_CACHE_MS = 1_250L;

    private final GameCatalogService gameCatalogService;
    private final GameJdbcRepository repo;
    private final WalletService walletService;
    private final LeaderBoardService leaderBoardService;
        private final GameRealtimePublisher realtimePublisher;
    private final GameRuleConfigRepository ruleConfigRepository;
    private final GameConfigActivationService gameConfigActivationService;
    private final ObjectMapper mapper = new ObjectMapper();

    private final Map<String, RoomRuntime> runtimes = new ConcurrentHashMap<>();
    private volatile GameInfo taiXiuGame;
    private volatile long lastRoomReloadAt;
    private volatile long lastLobbyBroadcastAt;
    private final ExecutorService leaderboardExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "taixiu-leaderboard-refresh");
        thread.setDaemon(true);
        return thread;
    });
    private final AtomicBoolean leaderboardRefreshQueued = new AtomicBoolean();

    public TaiXiuService(GameCatalogService gameCatalogService,
                         GameJdbcRepository repo,
                         WalletService walletService,
                         LeaderBoardService leaderBoardService,
                         GameRealtimePublisher realtimePublisher,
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

    public record BetChip(String selectionCode, long amount) {}

    public record PlaceBetRequest(String clientRequestId, Long expectedRoundId, List<BetChip> chips) {}

    public record PlaceBetResponse(
            long roundId,
            long betId,
            long totalStake,
            long balanceAfter,
            int countdownSeconds,
            Map<String, Long> selectionTotals
    ) {}

    public record DiceResult(int d1, int d2, int d3) {
        int sum() {
            return d1 + d2 + d3;
        }

        boolean isTriple() {
            return d1 == d2 && d2 == d3;
        }

        String winner() {
            if (isTriple()) return "BAO";
            return sum() >= 11 ? "TAI" : "XIU";
        }

        List<Integer> asList() {
            return List.of(d1, d2, d3);
        }
    }

    public record RoomSummary(
            String roomCode,
            String roomName,
            String tier,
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
            int taiPercent,
            int xiuPercent,
            int baoPercent,
            long totalBetAmount,
            int totalPlayers,
            List<String> recentResults,
            List<Long> chipOptions,
            String hint,
            Map<String, Object> ruleConfig
    ) {}

    public record RoomState(
            String roomCode,
            String roomName,
            String tier,
            String phase,
            long roundId,
            long roundNo,
            int countdownSeconds,
            long minBet,
            long maxBet,
            List<Long> chipOptions,
            Map<String, Long> betTotals,
            long totalBetAmount,
            int totalPlayers,
            List<Integer> dice,
            int sum,
            boolean bao,
            String winner,
            String winnerLabel,
            int taiPercent,
            int xiuPercent,
            int baoPercent,
            List<String> recentResults,
            List<Map<String, Object>> history,
            List<Map<String, Object>> recentEvents,
            String announcement,
            Map<String, Object> ruleConfig,
            Long currentBalance,
            Long userStake,
            Long userPayout,
            Long userNet,
            String userMainSelection,
            String userBetStatus,
            String userResultText,
            List<RoomSummary> rooms,
            long serverTimeEpochMs,
            long phaseEndsAtEpochMs,
            boolean bettingOpen
    ) {}

    private enum Phase {
        BETTING,
        REVEAL,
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
        int revealSeconds = REVEAL_SECONDS;
        final String tier;
        volatile Phase phase = Phase.SETTLED;
        volatile long currentRoundId;
        volatile long currentRoundNo;
        volatile LocalDateTime closeBetsAt;
        volatile LocalDateTime revealUntil;
        volatile LocalDateTime settledAt;
        volatile DiceResult currentResult;
        final int maxPlayers;
        final String status;
        volatile GameRuleOddsConfig ruleOddsConfig;
        volatile Map<String, Object> rulePayload = Map.of();
        volatile Map<String, BigDecimal> odds = Map.of();
        volatile long sharedRoundId = -1L;
        volatile long statsCachedAt;
        volatile long historyCachedAt;
        volatile Map<String, Long> cachedTotals = Map.of();
        volatile long cachedTotalBetAmount;
        volatile int cachedTotalPlayers;
        volatile List<Map<String, Object>> cachedHistory = List.of();
        volatile Map<String, Integer> cachedRates = Map.of("TAI", 50, "XIU", 50, "BAO", 0);
        volatile List<String> cachedRecentResults = List.of();
        volatile List<Map<String, Object>> cachedRecentEvents = List.of();

        RoomRuntime(GameJdbcRepository.BaccaratRoomRow row) {
            this.roomId = row.roomId();
            this.roomCode = row.roomCode();
            this.roomName = row.name();
            this.baseMinBet = row.minBet();
            this.baseMaxBet = row.maxBet();
            this.effectiveMinBet = row.minBet();
            this.effectiveMaxBet = row.maxBet();
            this.tier = roomTier(row.roomCode(), row.name(), row.minBet(), row.maxBet());
            this.maxPlayers = row.maxPlayers() == null ? 0 : row.maxPlayers();
            this.status = row.status() == null ? "ACTIVE" : row.status();
        }
    }

    @PostConstruct
    public void init() {
        loadRooms();
    }

    @PreDestroy
    public void shutdown() {
        leaderboardExecutor.shutdownNow();
    }

    @Scheduled(fixedRate = 500L, initialDelay = 1500L)
    public void tick() {
        loadRoomsIfDue();
        long now = System.currentTimeMillis();
        boolean publishLobby = now - lastLobbyBroadcastAt >= LOBBY_BROADCAST_INTERVAL_MS;
        List<RoomSummary> lobby = publishLobby ? new ArrayList<>() : null;

        for (RoomRuntime runtime : runtimes.values()) {
            synchronized (runtime.lock) {
                ensureRound(runtime);
                advanceRoom(runtime);
                RoomState snapshot = buildRoomStateSnapshot(runtime, null);
                realtimePublisher.publishTaiXiuRoom(runtime.roomCode, snapshot);
                if (publishLobby) {
                    lobby.add(buildRoomSummary(runtime, snapshot));
                }
            }
        }

        if (publishLobby && lobby != null) {
            lobby.sort(Comparator.comparing(RoomSummary::roomCode));
            realtimePublisher.publishTaiXiuRooms(lobby);
            lastLobbyBroadcastAt = now;
        }
    }

    public List<RoomSummary> listRoomsSnapshot() {
        loadRoomsIfDue();
        List<RoomSummary> out = new ArrayList<>();
        for (RoomRuntime runtime : runtimes.values()) {
            synchronized (runtime.lock) {
                ensureRound(runtime);
                advanceRoom(runtime);
                RoomState snapshot = buildRoomStateSnapshot(runtime, null);
                out.add(buildRoomSummary(runtime, snapshot));
            }
        }
        out.sort(Comparator.comparing(RoomSummary::roomCode));
        return out;
    }

    public RoomState getRoomStateSnapshot(String roomCode, Long viewerUserId) {
        RoomRuntime runtime = getRuntime(roomCode);
        synchronized (runtime.lock) {
            ensureRound(runtime);
            advanceRoom(runtime);
            return buildRoomStateSnapshot(runtime, viewerUserId);
        }
    }

    private RoomState buildRoomStateSnapshot(RoomRuntime runtime, Long viewerUserId) {
            refreshSharedCache(runtime, false);
            Map<String, Long> totals = runtime.cachedTotals;
            long totalBetAmount = runtime.cachedTotalBetAmount;
            int totalPlayers = runtime.cachedTotalPlayers;
            List<Map<String, Object>> history = runtime.cachedHistory;
            Map<String, Integer> rates = runtime.cachedRates;
            List<String> recentResults = runtime.cachedRecentResults;
            List<Map<String, Object>> recentEvents = runtime.cachedRecentEvents;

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
                            userResultText = "Won +" + userNet + " chips";
                        } else if (userNet < 0) {
                            userResultText = "Lost " + userNet + " chips";
                        } else {
                            userResultText = "Refunded ±0 chips";
                        }
                    } else if ("PLACED".equalsIgnoreCase(userBetStatus)) {
                        userResultText = "Bet placed -" + userStake + " chips";
                    }
                }
            }

            DiceResult result = runtime.currentResult;
            boolean showDice = result != null && ((runtime.phase == Phase.REVEAL && secondsLeft(runtime) <= 3)
                    || runtime.phase == Phase.SETTLED);
            List<Integer> dice = showDice ? result.asList() : List.of();
            int sum = showDice ? result.sum() : 0;
            boolean bao = showDice && result.isTriple();
            String winner = showDice ? result.winner() : null;

            return new RoomState(
                    runtime.roomCode,
                    runtime.roomName,
                    runtime.tier,
                    runtime.phase.name(),
                    runtime.currentRoundId,
                    runtime.currentRoundNo,
                    secondsLeft(runtime),
                    runtime.effectiveMinBet,
                    runtime.effectiveMaxBet,
                    chipOptions(runtime.roomCode, runtime.effectiveMinBet, runtime.effectiveMaxBet),
                    totals,
                    totalBetAmount,
                    totalPlayers,
                    dice,
                    sum,
                    bao,
                    winner,
                    showDice ? winnerLabel(winner) : "Waiting for the reveal",
                    rates.getOrDefault("TAI", 50),
                    rates.getOrDefault("XIU", 50),
                    rates.getOrDefault("BAO", 0),
                    recentResults,
                    history,
                    recentEvents,
                    buildAnnouncement(runtime, result, totalPlayers, totalBetAmount),
                    runtime.rulePayload,
                    currentBalance,
                    userStake,
                    userPayout,
                    userNet,
                    userMainSelection,
                    userBetStatus,
                    userResultText,
                    List.of(),
                    System.currentTimeMillis(),
                    phaseEndsAtEpochMs(runtime),
                    isBettingOpen(runtime)
            );
    }

    public PlaceBetResponse placeBet(String roomCode, long userId, PlaceBetRequest req) {
        if (req == null || req.chips() == null || req.chips().isEmpty()) {
            throw new IllegalArgumentException("Bet data is missing.");
        }

        RoomRuntime runtime = getRuntime(roomCode);
        synchronized (runtime.lock) {
            ensureRound(runtime);
            advanceRoom(runtime);

            if (req.expectedRoundId() != null && req.expectedRoundId() > 0
                    && req.expectedRoundId() != runtime.currentRoundId) {
                throw new IllegalStateException("The game has moved to a new round. Please place your bet again.");
            }

            if (!isBettingOpen(runtime)) {
                repo.insertRoomEvent(runtime.roomId, runtime.currentRoundId, "BET_REJECTED", json(Map.of(
                        "reason", "BETTING_CLOSED",
                        "userId", userId,
                        "roomCode", runtime.roomCode
                )));
                throw new IllegalStateException("The betting time for this room has ended.");
            }

            List<BetChip> normalized = normalizeBets(req.chips());
            String requestedSelection = normalized.get(0).selectionCode();
            String lockedSelection = findLockedMainSelection(runtime.currentRoundId, userId);
            if (lockedSelection != null && !lockedSelection.equals(requestedSelection)) {
                throw new IllegalStateException(
                        "You already bet on " + winnerLabel(lockedSelection)
                                + " in this round, so you cannot switch to "
                                + winnerLabel(requestedSelection) + ".");
            }

            GameJdbcRepository.UserRoundSummary existingSummary =
                    repo.findUserRoundSummary(runtime.currentRoundId, userId);
            long existingStake = existingSummary == null ? 0L : Math.max(0L, existingSummary.totalStake());
            long totalStake = normalized.stream().mapToLong(BetChip::amount).sum();
            long totalStakeAfter = existingStake + totalStake;
            if (existingStake <= 0 && totalStake < runtime.effectiveMinBet) {
                throw new IllegalArgumentException("The total bet is below the room minimum.");
            }
            if (totalStakeAfter > runtime.effectiveMaxBet) {
                throw new IllegalArgumentException("The total bet exceeds the room limit of "
                        + runtime.effectiveMaxBet + " chips.");
            }

            for (BetChip chip : normalized) {
                if (chip.amount() <= 0) {
                    throw new IllegalArgumentException("The bet amount is invalid.");
                }
                if (existingStake <= 0 && chip.amount() > runtime.effectiveMaxBet) {
                    throw new IllegalArgumentException("A betting selection exceeds the room maximum.");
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
                            "TAIXIU_MAIN",
                            chip.selectionCode(),
                            chip.amount(),
                            oddsForSelection(runtime, chip.selectionCode())
                    );
                }
                walletService.debit(walletId, "TAIXIU_BET", totalStake, "BET", betId, "TX_BET_" + betId);
                GameInfo game = getGame();
                if (game != null && totalStake > 0) {
                    double rate = repo.getJackpotRate(game.id());
                    long contrib = BigDecimal.valueOf(totalStake)
                            .multiply(BigDecimal.valueOf(rate))
                            .setScale(0, RoundingMode.HALF_UP)
                            .longValue();
                    if (contrib > 0) {
                        repo.addJackpotContribution(game.id(), contrib);
                    }
                }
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
            invalidateSharedCache(runtime, true);
            realtimePublisher.publishTaiXiuRoom(runtime.roomCode, buildRoomStateSnapshot(runtime, null));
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

    private void loadRoomsIfDue() {
        long now = System.currentTimeMillis();
        if (!runtimes.isEmpty() && now - lastRoomReloadAt < ROOM_RELOAD_INTERVAL_MS) {
            return;
        }
        loadRooms();
    }

    private void loadRooms() {
        lastRoomReloadAt = System.currentTimeMillis();
        GameInfo game = getGame();
        if (game == null) {
            return;
        }

        List<GameJdbcRepository.BaccaratRoomRow> rows = repo.listBaccaratRooms(GAME_CODE);

        Set<String> activeCodes = rows.stream()
                .map(GameJdbcRepository.BaccaratRoomRow::roomCode)
                .collect(Collectors.toSet());

        runtimes.keySet().removeIf(code -> !activeCodes.contains(code));

        for (GameJdbcRepository.BaccaratRoomRow row : rows) {
            runtimes.computeIfAbsent(row.roomCode(), key -> new RoomRuntime(row));
        }
    }

    private void ensureRound(RoomRuntime runtime) {
        if (runtime.currentRoundId != 0L && runtime.phase != Phase.SETTLED) {
            return;
        }
        if (runtime.phase == Phase.SETTLED && runtime.settledAt != null
                && LocalDateTime.now().isBefore(runtime.settledAt.plusSeconds(SETTLED_SECONDS))) {
            return;
        }
        openRound(runtime);
    }

    private void openRound(RoomRuntime runtime) {
        GameInfo game = getGame();
        if (game == null) {
            throw new IllegalStateException("Game TAIXIU_01 was not found");
        }
        gameConfigActivationService.activateDueForNextRound(GAME_CODE, runtime.roomCode);
        refreshRuleConfig(runtime);

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime closeBetsAt = now.plusSeconds(runtime.bettingSeconds);
        long roundId = repo.createBaccaratRound(
                game.id(), runtime.roomId, now, closeBetsAt, "BETTING", runtime.ruleOddsConfig);
        long roundNo = repo.findRoundNo(roundId);

        runtime.currentRoundId = roundId;
        runtime.currentRoundNo = roundNo;
        runtime.phase = Phase.BETTING;
        runtime.closeBetsAt = closeBetsAt;
        runtime.revealUntil = null;
        runtime.settledAt = null;
        runtime.currentResult = null;
        invalidateSharedCache(runtime, true);

        repo.insertRoomEvent(runtime.roomId, roundId, "ROUND_OPEN", json(Map.of(
                "roundId", roundId,
                "roundNo", roundNo,
                "closeBetsAt", closeBetsAt.toString(),
                "hint", "Please place your bets"
        )));
    }

    private void advanceRoom(RoomRuntime runtime) {
        LocalDateTime now = LocalDateTime.now();
        if (runtime.phase == Phase.BETTING) {
            if (runtime.closeBetsAt != null && !now.isBefore(runtime.closeBetsAt)) {
                runtime.currentResult = roll(runtime);
                runtime.phase = Phase.REVEAL;
                runtime.revealUntil = now.plusSeconds(runtime.revealSeconds);
                repo.updateRoundStatus(runtime.currentRoundId, "REVEAL");
                repo.insertRoomEvent(runtime.roomId, runtime.currentRoundId, "BOWL_SHAKE", json(Map.of(
                        "diceHidden", true,
                        "revealAt", runtime.revealUntil.minusSeconds(3).toString()
                )));
                // Push the phase change before wallet/history settlement so the bowl animation starts immediately.
                invalidateSharedCache(runtime, true);
                realtimePublisher.publishTaiXiuRoom(runtime.roomCode, buildRoomStateSnapshot(runtime, null));
                settleRound(runtime);
            }
            return;
        }

        if (runtime.phase == Phase.REVEAL) {
            if (runtime.revealUntil != null && !now.isBefore(runtime.revealUntil)) {
                runtime.phase = Phase.SETTLED;
                runtime.settledAt = now;
            }
        }
    }

    private DiceResult roll(RoomRuntime runtime) {
        String seed = UUID.randomUUID() + ":" + runtime.roomCode + ":" + runtime.currentRoundNo;
        int d1 = randomDice(seed.hashCode());
        int d2 = randomDice(seed.hashCode() * 31 + 7);
        int d3 = randomDice(seed.hashCode() * 17 + 11);
        return new DiceResult(d1, d2, d3);
    }

    private int randomDice(int salt) {
        int value = Math.abs((int) (System.nanoTime() ^ salt ^ UUID.randomUUID().hashCode()));
        return (value % 6) + 1;
    }

    private void settleRound(RoomRuntime runtime) {
        DiceResult result = runtime.currentResult;
        if (result == null) {
            return;
        }

        List<GameJdbcRepository.PendingBetItemRow> items = repo.findPendingBetItems(runtime.currentRoundId);
        Map<Long, Long> betCredits = new LinkedHashMap<>();
        Map<Long, Long> betUsers = new LinkedHashMap<>();
        List<GameJdbcRepository.BetItemSettlement> itemSettlements = new ArrayList<>();
        for (GameJdbcRepository.PendingBetItemRow item : items) {
            long payout = payoutFor(runtime, item.selectionCode(), item.stake(), result);
            String resultStatus = payout > 0 ? "WIN" : "LOSE";
            itemSettlements.add(new GameJdbcRepository.BetItemSettlement(item.itemId(), payout, resultStatus));
            betCredits.merge(item.betId(), payout, Long::sum);
            betUsers.putIfAbsent(item.betId(), item.userId());
        }

        // Write payouts for all items in a single History transaction. The bet status
        // remains PLACED so the client cannot read a partial snapshot and incorrectly report a loss.
        repo.applyBetItemSettlementsAtomically(itemSettlements);

        for (Map.Entry<Long, Long> entry : betCredits.entrySet()) {
            long betId = entry.getKey();
            long credit = entry.getValue();
            Long userId = betUsers.get(betId);
            if (credit > 0 && userId != null) {
                long walletId = walletService.ensureWallet(userId);
                walletService.credit(walletId, "TAIXIU_WIN", credit, "ROUND", runtime.currentRoundId, "TX_WIN_" + betId);
            }
        }

        // Publish SETTLED only after item payouts and wallet credits are complete. This ensures
        // the website and mobile app always receive the same result and balance.
        repo.markBetsSettledAtomically(new ArrayList<>(betCredits.keySet()));

        Long jackpotWinnerUserId = null;
        long jackpotWin = 0L;
        GameInfo game = getGame();
        if (game != null && result.d1() == 6 && result.d2() == 6 && result.d3() == 6) {
            GameJdbcRepository.PendingBetItemRow jackpotItem = items.stream()
                    .filter(item -> "TAI".equalsIgnoreCase(item.selectionCode()))
                    .max(Comparator.comparingLong(GameJdbcRepository.PendingBetItemRow::stake))
                    .orElse(null);
            long jackpotPool = repo.getJackpotPool(game.id());
            if (jackpotItem != null && jackpotPool > 0) {
                jackpotWinnerUserId = jackpotItem.userId();
                jackpotWin = jackpotPool;
                long walletId = walletService.ensureWallet(jackpotWinnerUserId);
                walletService.credit(walletId, "TAIXIU_JACKPOT", jackpotWin, "ROUND", runtime.currentRoundId, "TX_JP_" + runtime.currentRoundId);
                repo.jackpotWinAndCarryOver(game.id(), runtime.currentRoundId, jackpotWinnerUserId, jackpotWin, 0L);
                repo.insertRoomEvent(runtime.roomId, runtime.currentRoundId, "JACKPOT_WIN", json(Map.of(
                        "winnerUserId", jackpotWinnerUserId,
                        "amount", jackpotWin,
                        "trigger", "TRIPLE_SIX"
                )));
            }
        }

        LocalDateTime settledAt = LocalDateTime.now();
        Map<String, Object> outcomeJsonMap = new LinkedHashMap<>();
        outcomeJsonMap.put("game", GAME_CODE);
        outcomeJsonMap.put("roomCode", runtime.roomCode);
        outcomeJsonMap.put("roundId", runtime.currentRoundId);
        outcomeJsonMap.put("roundNo", runtime.currentRoundNo);
        outcomeJsonMap.put("dice", result.asList());
        outcomeJsonMap.put("sum", result.sum());
        outcomeJsonMap.put("bao", result.isTriple());
        outcomeJsonMap.put("winner", result.winner());
        outcomeJsonMap.put("winnerLabel", winnerLabel(result.winner()));
        outcomeJsonMap.put("seed", runtime.roomCode + ":" + runtime.currentRoundNo);
        outcomeJsonMap.put("hash", sha256(runtime.roomCode + ":" + runtime.currentRoundNo + ":" + result.asList()));
        outcomeJsonMap.put("settledAt", settledAt.toString());
        outcomeJsonMap.put("jackpotWinnerUserId", jackpotWinnerUserId);
        outcomeJsonMap.put("jackpotWin", jackpotWin);

        String outcomeJson = json(outcomeJsonMap);
        repo.updateRoundStatusAndOutcome(runtime.currentRoundId, "SETTLED", settledAt, outcomeJson);
        repo.insertGameResult(runtime.currentRoundId,
                Objects.toString(outcomeJsonMap.get("hash"), ""),
                Objects.toString(outcomeJsonMap.get("seed"), ""));
        repo.insertRoomEvent(runtime.roomId, runtime.currentRoundId, "ROUND_RESULT", outcomeJson);
        repo.insertRoomEvent(runtime.roomId, runtime.currentRoundId, "PAYOUT_DONE", json(Map.of(
                "winner", result.winner(),
                "winnerLabel", winnerLabel(result.winner()),
                "sum", result.sum(),
                "bao", result.isTriple()
        )));
        invalidateSharedCache(runtime, true);
        queueLeaderboardRefresh();
    }

    private void refreshSharedCache(RoomRuntime runtime, boolean forceHistory) {
        long now = System.currentTimeMillis();
        boolean roundChanged = runtime.sharedRoundId != runtime.currentRoundId;
        if (roundChanged || now - runtime.statsCachedAt >= ROUND_STATS_CACHE_MS) {
            Map<String, Long> totals = runtime.currentRoundId > 0
                    ? repo.sumRoundSelectionTotals(runtime.currentRoundId)
                    : Map.of();
            runtime.cachedTotals = Map.copyOf(totals);
            runtime.cachedTotalBetAmount = totals.values().stream().mapToLong(Long::longValue).sum();
            runtime.cachedTotalPlayers = runtime.currentRoundId > 0
                    ? repo.countPlayersInRound(runtime.currentRoundId)
                    : 0;
            runtime.statsCachedAt = now;
            runtime.sharedRoundId = runtime.currentRoundId;
        }

        if (roundChanged || forceHistory || now - runtime.historyCachedAt >= HISTORY_CACHE_MS) {
            List<GameJdbcRepository.RoundOutcomeRow> historyRows = repo.findRecentSettledOutcomes(runtime.roomId, 60);
            runtime.cachedHistory = List.copyOf(buildHistory(historyRows));
            runtime.cachedRates = Map.copyOf(buildRates(historyRows));
            runtime.cachedRecentResults = List.copyOf(buildRecentResults(historyRows, 12));
            runtime.cachedRecentEvents = List.copyOf(repo.findRecentRoomEvents(runtime.roomId, 14));
            runtime.historyCachedAt = now;
        }
    }

    private void invalidateSharedCache(RoomRuntime runtime, boolean includeHistory) {
        runtime.statsCachedAt = 0L;
        if (includeHistory) {
            runtime.historyCachedAt = 0L;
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
                // Game settlement must not wait for leaderboard aggregation.
            } finally {
                leaderboardRefreshQueued.set(false);
            }
        });
    }

    private long payoutFor(RoomRuntime runtime, String selectionCode, long stake, DiceResult result) {
        if (result.isTriple()) {
            return 0L;
        }
        String normalized = selectionCode == null ? "" : selectionCode.trim().toUpperCase(Locale.ROOT);
        if (!Objects.equals(normalized, result.winner())) {
            return 0L;
        }
        return oddsForSelection(runtime, selectionCode).multiply(BigDecimal.valueOf(stake)).setScale(0, RoundingMode.DOWN).longValue();
    }

    private void refreshRuleConfig(RoomRuntime runtime) {
        try {
            GameRuleOddsConfig cfg = ruleConfigRepository.findForRoom(GAME_CODE, runtime.roomCode);
            runtime.ruleOddsConfig = cfg;
            Map<String, Object> ruleMap = parseJsonMap(cfg == null ? null : cfg.ruleConfigJson());
            Map<String, Object> oddsMap = parseJsonMap(cfg == null ? null : cfg.oddsParamsJson());

            // Finalize all operational values when the round opens. Even if an admin creates
            // a new schedule during play, it cannot change the limits or timing of the current round.
            runtime.effectiveMinBet = clampLong(ruleMap.get("minBet"), runtime.baseMinBet, 1L, 1_000_000_000L);
            runtime.effectiveMaxBet = clampLong(ruleMap.get("maxBet"), runtime.baseMaxBet,
                    runtime.effectiveMinBet, 1_000_000_000L);
            runtime.bettingSeconds = clampInt(ruleMap.get("bettingSeconds"), BETTING_SECONDS, 5, 120);
            runtime.revealSeconds = clampInt(ruleMap.get("revealSeconds"), REVEAL_SECONDS, 1, 30);

            runtime.rulePayload = cfg == null ? Map.of() : cfg.toPayload(ruleMap, oddsMap);
            runtime.odds = toOddsMap(oddsMap, Map.of(
                    "TAI", MAIN_ODDS,
                    "XIU", MAIN_ODDS
            ));
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to finalize the Tai Xiu configuration for the new round. The round was not opened to prevent using incorrect rules or odds.", ex);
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
        return (int) clampLong(value, fallback, min, max);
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

    private Map<String, BigDecimal> toOddsMap(Map<String, Object> raw, Map<String, BigDecimal> defaults) {
        Map<String, BigDecimal> out = new LinkedHashMap<>(defaults);
        if (raw == null) return out;
        for (Map.Entry<String, Object> e : raw.entrySet()) {
            BigDecimal v = decimalValue(e.getValue());
            if (v != null && v.signum() > 0) {
                out.put(e.getKey().trim().toUpperCase(Locale.ROOT), v);
            }
        }
        Object nested = raw.get("odds");
        if (nested instanceof Map<?, ?> m) {
            for (Map.Entry<?, ?> e : m.entrySet()) {
                if (e.getKey() == null) continue;
                BigDecimal v = decimalValue(e.getValue());
                if (v != null && v.signum() > 0) {
                    out.put(e.getKey().toString().trim().toUpperCase(Locale.ROOT), v);
                }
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
        if (runtime == null || selectionCode == null) return MAIN_ODDS;
        return runtime.odds.getOrDefault(selectionCode.trim().toUpperCase(Locale.ROOT), MAIN_ODDS);
    }

    private RoomSummary buildRoomSummary(RoomRuntime runtime) {
        return buildRoomSummary(runtime, buildRoomStateSnapshot(runtime, null));
    }

    private RoomSummary buildRoomSummary(RoomRuntime runtime, RoomState snapshot) {
        String lastWinner = snapshot.recentResults().isEmpty()
                ? null
                : snapshot.recentResults().get(snapshot.recentResults().size() - 1);
        boolean roomFull = runtime.maxPlayers > 0 && snapshot.totalPlayers() >= runtime.maxPlayers;

        return new RoomSummary(
                runtime.roomCode,
                runtime.roomName,
                runtime.tier,
                runtime.effectiveMinBet,
                runtime.effectiveMaxBet,
                runtime.maxPlayers,
                runtime.status,
                roomFull,
                !roomFull && "ACTIVE".equalsIgnoreCase(runtime.status),
                runtime.phase.name(),
                runtime.currentRoundNo,
                snapshot.countdownSeconds(),
                lastWinner,
                snapshot.taiPercent(),
                snapshot.xiuPercent(),
                snapshot.baoPercent(),
                snapshot.totalBetAmount(),
                snapshot.totalPlayers(),
                snapshot.recentResults(),
                chipOptions(runtime.roomCode, runtime.effectiveMinBet, runtime.effectiveMaxBet),
                roomHint(runtime),
                runtime.rulePayload
        );
    }

    private String roomHint(RoomRuntime runtime) {
        return switch (runtime.roomCode) {
            case "TX01" -> "An accessible room suitable for beginners.";
            case "TX02" -> "Moderate betting limits for steady play.";
            case "TX03" -> "Faster betting pace with higher chip values.";
            case "TX04" -> "An expert room with high limits.";
            case "TX05" -> "A VIP table with a larger pot.";
            case "TX06" -> "A premium room for high-roller chip players.";
            default -> "Choose a room that suits your current bankroll.";
        };
    }

    private String findLockedMainSelection(long roundId, long userId) {
        for (String code : repo.findUserSelectionCodes(roundId, userId)) {
            if (SELECTIONS.contains(code)) {
                return code;
            }
        }
        return null;
    }

    private List<BetChip> normalizeBets(List<BetChip> chips) {
        Map<String, Long> grouped = new LinkedHashMap<>();
        for (BetChip chip : chips) {
            if (chip == null || chip.selectionCode() == null || chip.selectionCode().isBlank()) {
                continue;
            }
            String code = chip.selectionCode().trim().toUpperCase(Locale.ROOT);
            if (!SELECTIONS.contains(code)) {
                throw new IllegalArgumentException("Unsupported betting selection: " + code);
            }
            grouped.merge(code, Math.max(0L, chip.amount()), Long::sum);
        }
        List<BetChip> normalized = grouped.entrySet().stream().map(e -> new BetChip(e.getKey(), e.getValue())).toList();
        if (normalized.size() > 1) {
            throw new IllegalArgumentException("Only one selection may be chosen per round: Big or Small.");
        }
        return normalized;
    }

    private Map<String, Integer> buildRates(List<GameJdbcRepository.RoundOutcomeRow> historyRows) {
        int tai = 0;
        int xiu = 0;
        int bao = 0;
        int total = 0;
        for (GameJdbcRepository.RoundOutcomeRow row : historyRows) {
            String winner = resolveHistoryWinner(parseOutcome(row.outcomeJson()));
            if (winner == null) continue;
            total++;
            if ("TAI".equalsIgnoreCase(winner)) tai++;
            else if ("XIU".equalsIgnoreCase(winner)) xiu++;
            else if ("BAO".equalsIgnoreCase(winner)) bao++;
        }
        if (total <= 0) {
            return Map.of("TAI", 50, "XIU", 50, "BAO", 0);
        }
        return Map.of(
                "TAI", (int) Math.round(tai * 100.0 / total),
                "XIU", (int) Math.round(xiu * 100.0 / total),
                "BAO", (int) Math.round(bao * 100.0 / total)
        );
    }

    private List<String> buildRecentResults(List<GameJdbcRepository.RoundOutcomeRow> historyRows, int limit) {
        List<String> out = new ArrayList<>();
        for (GameJdbcRepository.RoundOutcomeRow row : historyRows) {
            String winner = resolveHistoryWinner(parseOutcome(row.outcomeJson()));
            if (winner != null) {
                out.add(winner);
            }
            if (out.size() >= limit) break;
        }
        Collections.reverse(out);
        return out;
    }

    private List<Map<String, Object>> buildHistory(List<GameJdbcRepository.RoundOutcomeRow> historyRows) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (GameJdbcRepository.RoundOutcomeRow row : historyRows) {
            Map<String, Object> item = parseOutcome(row.outcomeJson());
            if (item.isEmpty()) continue;
            Map<String, Object> m = new LinkedHashMap<>();
            String resolvedWinner = resolveHistoryWinner(item);
            m.put("roundNo", row.roundNo());
            m.put("winner", resolvedWinner == null ? "--" : resolvedWinner);
            m.put("winnerLabel", resolvedWinner == null ? "--" : winnerLabel(resolvedWinner));
            m.put("sum", resolvedHistorySum(item));
            m.put("bao", "BAO".equals(resolvedWinner));
            m.put("dice", item.getOrDefault("dice", List.of()));
            m.put("settledAt", row.settledAt() == null ? null : row.settledAt().toString());
            out.add(m);
            if (out.size() >= 20) break;
        }
        return out;
    }

    private Map<String, Object> parseOutcome(String json) {
        if (json == null || json.isBlank()) return Map.of();
        try {
            return mapper.readValue(json, new TypeReference<Map<String, Object>>() {});
        } catch (Exception ignored) {
            return Map.of();
        }
    }

    private int resolvedHistorySum(Map<String, Object> item) {
        if (item == null || item.isEmpty()) return 0;
        Object diceRaw = item.get("dice");
        if (diceRaw instanceof List<?> dice && dice.size() >= 3) {
            int total = 0;
            int count = 0;
            for (Object value : dice) {
                if (count >= 3) break;
                try {
                    total += Integer.parseInt(String.valueOf(value));
                    count++;
                } catch (Exception ignored) { }
            }
            if (count == 3) return total;
        }
        Object sumRaw = item.get("sum");
        if (sumRaw instanceof Number number) return number.intValue();
        try { return Integer.parseInt(String.valueOf(sumRaw)); }
        catch (Exception ignored) { return 0; }
    }

    private String resolveHistoryWinner(Map<String, Object> item) {
        if (item == null || item.isEmpty()) return null;
        Object diceRaw = item.get("dice");
        if (diceRaw instanceof List<?> dice && dice.size() >= 3) {
            try {
                int d1 = Integer.parseInt(String.valueOf(dice.get(0)));
                int d2 = Integer.parseInt(String.valueOf(dice.get(1)));
                int d3 = Integer.parseInt(String.valueOf(dice.get(2)));
                if (d1 == d2 && d2 == d3) return "BAO";
                return d1 + d2 + d3 >= 11 ? "TAI" : "XIU";
            } catch (Exception ignored) { }
        }
        int sum = resolvedHistorySum(item);
        Object baoRaw = item.get("bao");
        boolean bao = Boolean.TRUE.equals(baoRaw) || "true".equalsIgnoreCase(String.valueOf(baoRaw));
        if (bao) return "BAO";
        if (sum > 0) return sum >= 11 ? "TAI" : "XIU";
        Object value = item.get("winner");
        if (value == null) return null;
        String normalized = value.toString().trim().toUpperCase(Locale.ROOT);
        return Set.of("TAI", "XIU", "BAO").contains(normalized) ? normalized : null;
    }

    private String parseWinner(String json) {
        return resolveHistoryWinner(parseOutcome(json));
    }

    private int secondsLeft(RoomRuntime runtime) {
        LocalDateTime end = phaseEndsAt(runtime);
        if (end == null) {
            return 0;
        }
        long millis = java.time.Duration.between(LocalDateTime.now(), end).toMillis();
        if (millis <= 0) {
            return 0;
        }
        return (int) Math.min(Integer.MAX_VALUE, (millis + 999L) / 1000L);
    }

    private boolean isBettingOpen(RoomRuntime runtime) {
        return runtime.phase == Phase.BETTING
                && runtime.closeBetsAt != null
                && LocalDateTime.now().isBefore(runtime.closeBetsAt);
    }

    private LocalDateTime phaseEndsAt(RoomRuntime runtime) {
        if (runtime.phase == Phase.BETTING) {
            return runtime.closeBetsAt;
        }
        if (runtime.phase == Phase.REVEAL) {
            return runtime.revealUntil;
        }
        return null;
    }

    private long phaseEndsAtEpochMs(RoomRuntime runtime) {
        LocalDateTime end = phaseEndsAt(runtime);
        return end == null ? 0L : end.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    private GameInfo getGame() {
        GameInfo local = taiXiuGame;
        if (local != null) return local;
        local = gameCatalogService.findByCode(GAME_CODE);
        taiXiuGame = local;
        return local;
    }

    private RoomRuntime getRuntime(String roomCode) {
        RoomRuntime runtime = runtimes.get(roomCode);
        if (runtime == null) {
            loadRooms();
            runtime = runtimes.get(roomCode);
        }
        if (runtime == null) {
            throw new IllegalArgumentException("Room not found: " + roomCode);
        }
        return runtime;
    }

    private List<Long> chipOptions(String roomCode, long minBet, long maxBet) {
        List<Long> suggested = switch (roomCode) {
            case "TX01" -> List.of(10L, 20L, 50L, 100L, 200L, 500L);
            case "TX02" -> List.of(50L, 100L, 200L, 500L, 1000L, 2000L);
            case "TX03" -> List.of(100L, 500L, 1000L, 2000L, 5000L, 10000L);
            case "TX04" -> List.of(500L, 1000L, 2000L, 5000L, 10000L, 20000L);
            case "TX05" -> List.of(1000L, 2000L, 5000L, 10000L, 20000L, 50000L);
            case "TX06" -> List.of(5000L, 10000L, 20000L, 50000L, 100000L, 200000L);
            default -> List.of(minBet, minBet * 2, minBet * 5, minBet * 10, minBet * 20, minBet * 50);
        };
        LinkedHashMap<Long, Boolean> unique = new LinkedHashMap<>();
        unique.put(minBet, true);
        for (Long chip : suggested) {
            if (chip != null && chip >= minBet && chip <= maxBet) unique.put(chip, true);
        }
        if (unique.size() == 1 && maxBet > minBet) unique.put(maxBet, true);
        return new ArrayList<>(unique.keySet());
    }

    private String buildAnnouncement(RoomRuntime runtime, DiceResult result, int totalPlayers, long totalBetAmount) {
        return switch (runtime.phase) {
            case BETTING -> "Place your bets within " + runtime.bettingSeconds + " seconds • " + totalPlayers + " players • " + totalBetAmount + " chips";
            case REVEAL -> {
                int left = secondsLeft(runtime);
                if (left > 3) {
                    yield "Shaking the bowl... preparing to reveal the result";
                }
                if (result == null) {
                    yield "Revealing the dice";
                }
                yield "Result: " + winnerLabel(result.winner()) + " • " + result.asList() + " • Total " + result.sum();
            }
            case SETTLED -> "Preparing for the next round";
        };
    }

    private static String roomTier(String roomCode, String roomName, long minBet, long maxBet) {
        return switch (roomCode) {
            case "TX01" -> "Beginner";
            case "TX02" -> "Standard";
            case "TX03" -> "Expert";
            case "TX04" -> "Master";
            case "TX05" -> "Diamond";
            case "TX06" -> "Supreme";
            default -> roomName + " • " + minBet + "-" + maxBet;
        };
    }

    private String winnerLabel(String winner) {
        return switch (winner == null ? "" : winner.toUpperCase(Locale.ROOT)) {
            case "TAI" -> "Big";
            case "XIU" -> "Small";
            case "BAO" -> "Triple";
            default -> "Waiting";
        };
    }

    private String json(Object value) {
        try {
            return mapper.writeValueAsString(value);
        } catch (Exception e) {
            throw new IllegalStateException("Unable to serialize JSON", e);
        }
    }

    private String sha256(String source) {
        try {
            byte[] dig = MessageDigest.getInstance("SHA-256").digest(source.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : dig) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            return Integer.toHexString(source.hashCode());
        }
    }
}
