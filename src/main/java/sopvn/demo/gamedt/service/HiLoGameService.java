package sopvn.demo.gamedt.service;

import org.springframework.stereotype.Service;
import sopvn.demo.core.dto.GameDetailDto;
import sopvn.demo.core.repository.GameRepository;
import sopvn.demo.core.service.WalletService;
import sopvn.demo.gamedt.dto.hilo.HiloActionResponse;
import sopvn.demo.gamedt.dto.hilo.HiloCardView;
import sopvn.demo.gamedt.dto.hilo.HiloRoundHistoryItem;
import sopvn.demo.gamedt.dto.hilo.HiloStateResponse;
import sopvn.demo.gamedt.repository.HiloHistoryRepository;
import sopvn.demo.game.service.LeaderBoardService;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class HiLoGameService {

    private static final String HILO_GAME_CODE = "HILO_DT_01";
    private static final BigDecimal HOUSE_FACTOR = new BigDecimal("0.92");
    private static final int MULTIPLIER_SCALE = 4;
    private static final int PLAYING_SKIP_LIMIT = 3;
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("dd/MM HH:mm:ss");
    private static final AtomicLong UI_ROUND_SEQ = new AtomicLong(1000);

    private final Map<String, SessionState> sessions = new ConcurrentHashMap<>();
    private final WalletService walletService;
    private final GameRepository gameRepository;
    private final HiloHistoryRepository historyRepository;
    private final LeaderBoardService leaderBoardService;
    private final MiniGameRuleConfigService ruleConfigService;

    public HiLoGameService(WalletService walletService,
                           GameRepository gameRepository,
                           HiloHistoryRepository historyRepository,
                           LeaderBoardService leaderBoardService,
                           MiniGameRuleConfigService ruleConfigService) {
        this.walletService = walletService;
        this.gameRepository = gameRepository;
        this.historyRepository = historyRepository;
        this.leaderBoardService = leaderBoardService;
        this.ruleConfigService = ruleConfigService;
    }

    public HiloActionResponse getState(String sessionKey, long userId) {
        SessionState state = getOrCreatePreviewState(sessionKey);
        return HiloActionResponse.ok("OK", toResponse(state, userId));
    }

    public HiloActionResponse start(String sessionKey, long userId, long stake) {
        SessionState s = getOrCreatePreviewState(sessionKey);

        if (stake <= 0) {
            return HiloActionResponse.error("The bet amount must be greater than 0", toResponse(s, userId));
        }

        if (s.started && "PLAYING".equals(s.status)) {
            return HiloActionResponse.error("You still have a game in progress", toResponse(s, userId));
        }

        MiniGameRuleConfigService.MiniRuleConfig roundConfig =
                ruleConfigService.loadForNewRound(HILO_GAME_CODE);

        GameDetailDto game = gameRepository.findActiveGameByCode(HILO_GAME_CODE);
        if (game == null) {
            return HiloActionResponse.error("No Hilo game found running", toResponse(s, userId));
        }
        if (stake < game.getMinBet() || stake > game.getMaxBet()) {
            return HiloActionResponse.error("The bet must be from " + game.getMinBet() + " arrive " + game.getMaxBet(), toResponse(s, userId));
        }

        long walletId = walletService.ensureWallet(userId);
        long balance = walletService.getAvailableBalance(walletId);
        if (balance < stake) {
            return HiloActionResponse.error("Chip not enough to enter this game.", toResponse(s, userId));
        }

        long uiRoundRef = UI_ROUND_SEQ.incrementAndGet();
        long gameSessionId = 0L;
        long historyRoundId = 0L;
        long betId = 0L;

        try {
            gameSessionId = historyRepository.createGameSession(userId, game.getId(), "CHIP");
            historyRoundId = historyRepository.createRound(game.getId());
            ruleConfigService.snapshotRound(historyRoundId, roundConfig);
            betId = historyRepository.createBet(historyRoundId, userId, stake);

            walletService.debit(
                    walletId,
                    "BET",
                    stake,
                    "BET",
                    betId,
                    "HILO_BET_" + betId
            );
        } catch (Exception ex) {
            try {
                historyRepository.cancelBetAndRound(betId, historyRoundId,
                        buildOutcomeJson("CANCELED", null, s.startCard, s.currentCard, stake, 0L, BigDecimal.ONE, 0, "START_FAILED"));
                historyRepository.endGameSession(gameSessionId);
            } catch (Exception ignored) {
            }
            return HiloActionResponse.error("The board could not be initialized: " + safeMessage(ex), toResponse(s, userId));
        }

        s.walletId = walletId;
        s.gameId = game.getId();
        s.gameSessionId = gameSessionId;
        s.historyRoundId = historyRoundId;
        s.betId = betId;
        s.roundRef = uiRoundRef;
        s.status = "PLAYING";
        s.started = true;
        s.previewMode = false;
        s.stake = stake;
        s.currentMultiplier = BigDecimal.ONE.setScale(MULTIPLIER_SCALE, RoundingMode.DOWN);
        s.ruleConfig = roundConfig;
        s.revealedCard = null;
        s.lastOption = null;
        s.lastOutcome = null;
        s.skipRemaining = skipLimit(s.ruleConfig);
        s.pickCount = 0;
        s.startCard = s.currentCard;
        s.history = new ArrayList<>();
        s.history.add(s.currentCard);

        return HiloActionResponse.ok("The Hilo game has begun ", toResponse(s, userId));
    }

    public HiloActionResponse pick(String sessionKey, long userId, String optionRaw) {
        SessionState s = sessions.get(sessionKey);
        if (s == null || !s.started || !"PLAYING".equals(s.status)) {
            return HiloActionResponse.error("There is no game currently in play ", toResponse(getOrCreatePreviewState(sessionKey), userId));
        }

        String option = normalizeOption(optionRaw);
        if (option == null) {
            return HiloActionResponse.error("Invalid selection", toResponse(s, userId));
        }

        if (!isOptionAllowed(s.currentCard, option)) {
            return HiloActionResponse.error("Invalid selection", toResponse(s, userId));
        }

        if (s.remainingDeck.isEmpty()) {
            return cashout(sessionKey, userId);
        }

        MiniGameRuleConfigService.MiniRuleConfig cfg = s.ruleConfig == null ? ruleConfigService.load(HILO_GAME_CODE) : s.ruleConfig;
        Odds odds = computeOdds(s.currentCard, s.remainingDeck, cfg);
        BigDecimal selectedOdds = switch (option) {
            case "HIGH" -> odds.high;
            case "SAME" -> odds.same;
            case "LOW" -> odds.low;
            default -> BigDecimal.ZERO;
        };

        Card before = s.currentCard;
        Card next = s.remainingDeck.remove(0);

        boolean win = switch (option) {
            case "HIGH" -> next.rank > before.rank;
            case "SAME" -> next.rank == before.rank;
            case "LOW" -> next.rank < before.rank;
            default -> false;
        };

        s.lastOption = option;
        s.revealedCard = next;
        s.history.add(next);
        s.pickCount++;

        String selectionCode = option + "|" + cardText(before) + "->" + cardText(next);

        if (win) {
            try {
                historyRepository.createBetItem(
                        s.betId,
                        "HILO_PICK",
                        selectionCode,
                        s.stake,
                        selectedOdds,
                        0L,
                        "WIN"
                );
            } catch (Exception ignored) {
            }

            s.currentMultiplier = s.currentMultiplier
                    .multiply(selectedOdds)
                    .setScale(MULTIPLIER_SCALE, RoundingMode.DOWN);

            s.currentCard = next;
            s.lastOutcome = "WIN";
            s.skipRemaining = skipLimit(s.ruleConfig);

            return HiloActionResponse.ok("Guess correctly ", toResponse(s, userId));
        }

        try {
            historyRepository.createBetItem(
                    s.betId,
                    "HILO_PICK",
                    selectionCode,
                    s.stake,
                    selectedOdds,
                    0L,
                    "LOSE"
            );
        } catch (Exception ignored) {
        }

        s.currentCard = next;
        s.status = "LOST";
        s.previewMode = true;
        s.lastOutcome = "LOSE";

        String outcomeJson = buildOutcomeJson("LOSE", option, before, s.currentCard, s.stake, 0L, s.currentMultiplier, s.pickCount, null);
        finishHistoryRound(s, outcomeJson, null);

        addRoundHistory(s, "LOSE", 0L, -s.stake, s.startCard, s.currentCard);
        s.history = new ArrayList<>();

        return HiloActionResponse.ok("We lost ", toResponse(s, userId));
    }

    public HiloActionResponse skip(String sessionKey, long userId) {
        SessionState s = getOrCreatePreviewState(sessionKey);

        if (s.remainingDeck.isEmpty()) {
            s.remainingDeck = buildDeck();
            removeFirstMatchingCard(s.remainingDeck, s.currentCard);
            Collections.shuffle(s.remainingDeck);
        }

        if (!s.started || !"PLAYING".equals(s.status)) {
            Card next = s.remainingDeck.remove(0);
            s.currentCard = next;
            s.revealedCard = next;
            s.lastOutcome = "PREVIEW_SKIP";
            s.lastOption = null;
            s.previewMode = true;
            s.status = "IDLE";
            s.started = false;
            s.skipRemaining = 0;
            s.pickCount = 0;
            s.history = new ArrayList<>(List.of(next));
            return HiloActionResponse.ok("Previews are over.", toResponse(s, userId));
        }

        if (s.skipRemaining <= 0) {
            return HiloActionResponse.error("Skip count has expired.", toResponse(s, userId));
        }

        Card next = s.remainingDeck.remove(0);
        s.currentCard = next;
        s.revealedCard = next;
        s.history.add(next);
        s.lastOutcome = "SKIP";
        s.lastOption = null;
        s.skipRemaining--;

        return HiloActionResponse.ok("The current leaf has been skipped.", toResponse(s, userId));
    }

    public HiloActionResponse cashout(String sessionKey, long userId) {
        SessionState s = sessions.get(sessionKey);
        if (s == null || !s.started || !"PLAYING".equals(s.status)) {
            return HiloActionResponse.error("There are no games available for cashout.", toResponse(getOrCreatePreviewState(sessionKey), userId));
        }

        if (s.pickCount <= 0) {
            return HiloActionResponse.error("You must guess at least once to get cashout.", toResponse(s, userId));
        }

        long payout = currentPayoutLong(s);
        try {
            historyRepository.createBetItem(
                    s.betId,
                    "HILO_CASHOUT",
                    "CASHOUT|" + cardText(s.startCard) + "->" + cardText(s.currentCard),
                    s.stake,
                    s.currentMultiplier,
                    payout,
                    "WIN"
            );

            walletService.credit(
                    s.walletId,
                    "WIN",
                    payout,
                    "ROUND",
                    s.historyRoundId,
                    "HILO_CASHOUT_" + s.historyRoundId
            );
        } catch (Exception ex) {
            return HiloActionResponse.error("Chips cannot be added: " + safeMessage(ex), toResponse(s, userId));
        }

        s.status = "CASHED_OUT";
        s.previewMode = true;
        s.lastOutcome = "CASHOUT";

        String outcomeJson = buildOutcomeJson("CASHOUT", "CASHOUT", s.startCard, s.currentCard, s.stake, payout, s.currentMultiplier, s.pickCount, null);
        finishHistoryRound(s, outcomeJson, null);

        leaderBoardService.rebuildDailyLeaderboardByPayout(HILO_GAME_CODE);

        long net = payout - s.stake;
        addRoundHistory(s, "CASHOUT", payout, net, s.startCard, s.currentCard);
        s.history = new ArrayList<>();

        return HiloActionResponse.ok("Cashout successful", toResponse(s, userId));
    }

    private SessionState getOrCreatePreviewState(String sessionKey) {
        return sessions.computeIfAbsent(sessionKey, k -> newPreviewState());
    }

    private SessionState newPreviewState() {
        List<Card> deck = buildDeck();
        Collections.shuffle(deck);
        Card first = deck.remove(0);

        SessionState s = new SessionState();
        s.status = "IDLE";
        s.started = false;
        s.previewMode = true;
        s.stake = 0L;
        s.currentMultiplier = BigDecimal.ONE.setScale(MULTIPLIER_SCALE, RoundingMode.DOWN);
        s.currentCard = first;
        s.revealedCard = first;
        s.lastOption = null;
        s.lastOutcome = null;
        s.skipRemaining = 0;
        s.pickCount = 0;
        s.walletId = 0L;
        s.roundRef = 0L;
        s.gameId = 0L;
        s.gameSessionId = 0L;
        s.historyRoundId = 0L;
        s.betId = 0L;
        s.startCard = first;
        s.remainingDeck = deck;
        s.history = new ArrayList<>(List.of(first));
        s.recentRounds = new LinkedList<>();
        return s;
    }

    private HiloStateResponse toResponse(SessionState s, long userId) {
        MiniGameRuleConfigService.MiniRuleConfig cfg = s.ruleConfig == null ? ruleConfigService.load(HILO_GAME_CODE) : s.ruleConfig;
        Odds odds = (s.currentCard != null)
                ? computeOdds(s.currentCard, s.remainingDeck, cfg)
                : new Odds(zeroOdds(), zeroOdds(), zeroOdds());

        BigDecimal potentialWin = BigDecimal.valueOf(currentPayoutLong(s)).setScale(0, RoundingMode.DOWN);

        List<HiloCardView> history = (s.history == null ? List.<Card>of() : s.history).stream()
                .map(this::toCardView)
                .toList();

        boolean playing = s.started && "PLAYING".equals(s.status);

        boolean canPickHigh = playing && isOptionAllowed(s.currentCard, "HIGH");
        boolean canPickSame = playing && isOptionAllowed(s.currentCard, "SAME");
        boolean canPickLow = playing && isOptionAllowed(s.currentCard, "LOW");

        boolean canSkip = !playing || s.skipRemaining > 0;
        boolean canCashout = playing && s.pickCount > 0;

        long walletId = walletService.ensureWallet(userId);
        long chipBalance = walletService.getAvailableBalance(walletId);
        s.walletId = walletId;

        return new HiloStateResponse(
                s.status,
                s.stake,
                s.currentMultiplier,
                potentialWin,
                chipBalance,
                toCardView(s.currentCard),
                s.revealedCard != null ? toCardView(s.revealedCard) : null,
                s.lastOption,
                s.lastOutcome,
                odds.high,
                odds.same,
                odds.low,
                !playing,
                playing,
                canCashout,
                canSkip,
                canPickHigh,
                canPickSame,
                canPickLow,
                playing ? s.skipRemaining : 0,
                !playing,
                history,
                loadRecentRounds(userId, s),
                cfg.payload()
        );
    }

    private void finishHistoryRound(SessionState s, String outcomeJson, String rngSeed) {
        try {
            historyRepository.settleBetAndRound(s.betId, s.historyRoundId, outcomeJson);
            historyRepository.upsertGameResult(
                    s.historyRoundId,
                    UUID.randomUUID().toString().replace("-", ""),
                    rngSeed != null ? rngSeed : buildSeedText(s)
            );
            historyRepository.endGameSession(s.gameSessionId);
        } catch (Exception ignored) {
        }
    }

    private String buildSeedText(SessionState s) {
        StringBuilder sb = new StringBuilder();
        sb.append("start=").append(cardText(s.startCard));
        sb.append(";current=").append(cardText(s.currentCard));
        sb.append(";pickCount=").append(s.pickCount);
        sb.append(";skipRemaining=").append(s.skipRemaining);
        return sb.toString();
    }

    private List<HiloRoundHistoryItem> loadRecentRounds(long userId, SessionState s) {
        if (s.gameId <= 0) {
            return new ArrayList<>(s.recentRounds == null ? List.of() : s.recentRounds);
        }
        try {
            List<Object[]> rows = historyRepository.findRecentRounds(userId, s.gameId, 20);
            List<HiloRoundHistoryItem> result = new ArrayList<>();
            for (Object[] r : rows) {
                long roundRef = r[0] == null ? 0L : ((Number) r[0]).longValue();
                long stake = r[1] == null ? 0L : ((Number) r[1]).longValue();
                long payout = r[2] == null ? 0L : ((Number) r[2]).longValue();
                long net = r[3] == null ? 0L : ((Number) r[3]).longValue();
                String resultCode = r[4] == null ? "UNKNOWN" : String.valueOf(r[4]);
                String finishedAt = r[5] == null ? "" : String.valueOf(r[5]);
                String startCard = r[6] == null ? "---" : String.valueOf(r[6]);
                String endCard = r[7] == null ? "---" : String.valueOf(r[7]);
                result.add(new HiloRoundHistoryItem(roundRef, stake, payout, net, resultCode, finishedAt, startCard, endCard));
            }
            return result;
        } catch (Exception ex) {
            return new ArrayList<>(s.recentRounds == null ? List.of() : s.recentRounds);
        }
    }

    private void addRoundHistory(SessionState s,
                                 String result,
                                 long payout,
                                 long net,
                                 Card startCard,
                                 Card endCard) {
        if (s.recentRounds == null) {
            s.recentRounds = new LinkedList<>();
        }

        s.recentRounds.add(0, new HiloRoundHistoryItem(
                s.historyRoundId > 0 ? s.historyRoundId : s.roundRef,
                s.stake,
                payout,
                net,
                result,
                LocalDateTime.now().format(TIME_FMT),
                cardText(startCard),
                cardText(endCard)
        ));

        while (s.recentRounds.size() > 20) {
            s.recentRounds.remove(s.recentRounds.size() - 1);
        }
    }

    private String cardText(Card c) {
        if (c == null) return "---";
        return c.rankLabel() + suitSymbol(c.suit);
    }

    private String suitSymbol(String suit) {
        return switch (suit) {
            case "HEARTS" -> "♥";
            case "DIAMONDS" -> "♦";
            case "SPADES" -> "♠";
            default -> "♣";
        };
    }

    private long currentPayoutLong(SessionState s) {
        if (s == null || s.stake <= 0) return 0L;
        return BigDecimal.valueOf(s.stake)
                .multiply(s.currentMultiplier)
                .setScale(0, RoundingMode.DOWN)
                .longValue();
    }

    private BigDecimal zeroOdds() {
        return BigDecimal.ZERO.setScale(2, RoundingMode.DOWN);
    }

    private HiloCardView toCardView(Card c) {
        if (c == null) return null;
        return new HiloCardView(c.code(), c.rankLabel(), c.suit, c.color());
    }

    private Odds computeOdds(Card current, List<Card> remainingDeck, MiniGameRuleConfigService.MiniRuleConfig cfg) {
        long highCount = remainingDeck.stream().filter(c -> c.rank > current.rank).count();
        long sameCount = remainingDeck.stream().filter(c -> c.rank == current.rank).count();
        long lowCount = remainingDeck.stream().filter(c -> c.rank < current.rank).count();

        return new Odds(
                payoutOdds(remainingDeck.size(), highCount, cfg),
                payoutOdds(remainingDeck.size(), sameCount, cfg),
                payoutOdds(remainingDeck.size(), lowCount, cfg)
        );
    }

    private BigDecimal payoutOdds(int totalRemain, long favorableCount, MiniGameRuleConfigService.MiniRuleConfig cfg) {
        if (totalRemain <= 0 || favorableCount <= 0) {
            return zeroOdds();
        }

        return BigDecimal.valueOf(totalRemain)
                .divide(BigDecimal.valueOf(favorableCount), 6, RoundingMode.HALF_UP)
                .multiply(cfg.decimalOdds("houseFactor", HOUSE_FACTOR))
                .setScale(2, RoundingMode.DOWN);
    }

    private boolean isOptionAllowed(Card current, String option) {
        if (current == null || option == null) return false;

        return switch (option) {
            case "HIGH" -> current.rank < 13;
            case "SAME" -> true;
            case "LOW" -> current.rank > 1;
            default -> false;
        };
    }

    private int skipLimit(MiniGameRuleConfigService.MiniRuleConfig cfg) {
        try {
            MiniGameRuleConfigService.MiniRuleConfig effective =
                    cfg == null ? ruleConfigService.load(HILO_GAME_CODE) : cfg;
            return Math.max(0, effective.intRule("skipLimit", PLAYING_SKIP_LIMIT));
        } catch (Exception ex) {
            return PLAYING_SKIP_LIMIT;
        }
    }

    private String normalizeOption(String option) {
        if (option == null) return null;
        String v = option.trim().toUpperCase(Locale.ROOT);
        return switch (v) {
            case "HIGH", "SAME", "LOW" -> v;
            default -> null;
        };
    }

    private List<Card> buildDeck() {
        List<Card> deck = new ArrayList<>(52);
        String[] suits = {"CLUBS", "DIAMONDS", "HEARTS", "SPADES"};
        for (String suit : suits) {
            for (int rank = 1; rank <= 13; rank++) {
                deck.add(new Card(rank, suit));
            }
        }
        return deck;
    }

    private void removeFirstMatchingCard(List<Card> deck, Card current) {
        if (current == null) return;
        for (int i = 0; i < deck.size(); i++) {
            Card c = deck.get(i);
            if (c.rank == current.rank && Objects.equals(c.suit, current.suit)) {
                deck.remove(i);
                return;
            }
        }
    }

    private String safeMessage(Exception ex) {
        String m = ex.getMessage();
        return (m == null || m.isBlank()) ? "System error" : m;
    }

    private String buildOutcomeJson(String status,
                                    String option,
                                    Card startCard,
                                    Card endCard,
                                    long stake,
                                    long payout,
                                    BigDecimal multiplier,
                                    int pickCount,
                                    String note) {
        StringBuilder sb = new StringBuilder();
        sb.append('{');
        sb.append("\"engine\":\"HILO_DT\"");
        sb.append(",\"status\":\"").append(status).append("\"");
        if (option != null) {
            sb.append(",\"option\":\"").append(escapeJson(option)).append("\"");
        }
        sb.append(",\"startCard\":\"").append(escapeJson(cardText(startCard))).append("\"");
        sb.append(",\"endCard\":\"").append(escapeJson(cardText(endCard))).append("\"");
        sb.append(",\"stake\":").append(stake);
        sb.append(",\"payout\":").append(payout);
        sb.append(",\"multiplier\":").append(multiplier == null ? BigDecimal.ONE : multiplier);
        sb.append(",\"pickCount\":").append(pickCount);
        if (note != null && !note.isBlank()) {
            sb.append(",\"note\":\"").append(escapeJson(note)).append("\"");
        }
        sb.append('}');
        return sb.toString();
    }

    private String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private static class SessionState {
        String status;
        boolean started;
        boolean previewMode;
        long stake;
        BigDecimal currentMultiplier;
        Card currentCard;
        Card revealedCard;
        String lastOption;
        String lastOutcome;
        int skipRemaining;
        int pickCount;
        long walletId;
        long roundRef;
        long gameId;
        long gameSessionId;
        long historyRoundId;
        long betId;
        Card startCard;
        List<Card> remainingDeck;
        List<Card> history;
        List<HiloRoundHistoryItem> recentRounds;
        MiniGameRuleConfigService.MiniRuleConfig ruleConfig;
    }

    private record Odds(BigDecimal high, BigDecimal same, BigDecimal low) {}

    private static class Card {
        final int rank;
        final String suit;

        Card(int rank, String suit) {
            this.rank = rank;
            this.suit = suit;
        }

        String rankLabel() {
            return switch (rank) {
                case 1 -> "A";
                case 11 -> "J";
                case 12 -> "Q";
                case 13 -> "K";
                default -> String.valueOf(rank);
            };
        }

        String color() {
            return ("HEARTS".equals(suit) || "DIAMONDS".equals(suit)) ? "red" : "black";
        }

        String code() {
            return rankLabel() + "_" + suit;
        }
    }
}
