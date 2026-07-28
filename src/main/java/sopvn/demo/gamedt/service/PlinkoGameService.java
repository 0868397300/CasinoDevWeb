package sopvn.demo.gamedt.service;

import org.springframework.stereotype.Service;
import sopvn.demo.core.dto.GameDetailDto;
import sopvn.demo.core.repository.GameRepository;
import sopvn.demo.core.service.WalletService;
import sopvn.demo.gamedt.dto.plinko.PlinkoDropRequest;
import sopvn.demo.gamedt.dto.plinko.PlinkoRoundHistoryItem;
import sopvn.demo.gamedt.dto.plinko.PlinkoStateResponse;
import sopvn.demo.gamedt.repository.PlinkoHistoryRepository;
import sopvn.demo.game.service.LeaderBoardService;

import java.math.BigDecimal;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class PlinkoGameService {

    private static final String PLINKO_GAME_CODE = "PLINKO_DT_01";
    private static final int DEFAULT_ROWS = 14;
    private static final String DEFAULT_RISK = "MEDIUM";
    private static final int HISTORY_LIMIT = 20;
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("dd/MM HH:mm:ss");

    private final WalletService walletService;
    private final GameRepository gameRepository;
    private final MiniGameRuleConfigService ruleConfigService;
    private final PlinkoHistoryRepository historyRepository;
    private final LeaderBoardService leaderBoardService;
    private final Map<Long, List<PlinkoRoundHistoryItem>> roundMemory = new ConcurrentHashMap<>();
    private final Random random = new Random();

    public PlinkoGameService(WalletService walletService,
                             GameRepository gameRepository,
                             PlinkoHistoryRepository historyRepository,
                             LeaderBoardService leaderBoardService,
                             MiniGameRuleConfigService ruleConfigService) {
        this.walletService = walletService;
        this.gameRepository = gameRepository;
        this.historyRepository = historyRepository;
        this.leaderBoardService = leaderBoardService;
        this.ruleConfigService = ruleConfigService;
    }

    public PlinkoStateResponse getState(long userId) {
        long walletId = walletService.ensureWallet(userId);
        long balance = walletService.getAvailableBalance(walletId);

        MiniGameRuleConfigService.MiniRuleConfig cfg = ruleConfigService.load(PLINKO_GAME_CODE);
        int defaultRows = cfg.intRule("defaultRows", DEFAULT_ROWS);
        String defaultRisk = normalizeRisk(cfg.stringRule("defaultRisk", DEFAULT_RISK));

        return new PlinkoStateResponse(
                balance,
                defaultRows,
                defaultRisk,
                multipliersFor(defaultRows, defaultRisk, cfg),
                List.of(),
                -1,
                0.0,
                0L,
                0L,
                0L,
                loadRecentRounds(userId),
                cfg.payload()
        );
    }

    public PlinkoStateResponse drop(long userId, PlinkoDropRequest req) {
        MiniGameRuleConfigService.MiniRuleConfig cfg = ruleConfigService.loadForNewRound(PLINKO_GAME_CODE);
        int minRows = cfg.intRule("minRows", 8);
        int maxRows = cfg.intRule("maxRows", 16);
        int defaultRows = cfg.intRule("defaultRows", DEFAULT_ROWS);
        int rows = req.rows() > 0 ? Math.max(minRows, Math.min(maxRows, req.rows())) : defaultRows;
        String risk = normalizeRisk(req.risk());
        long stake = req.stake();

        GameDetailDto game = gameRepository.findActiveGameByCode(PLINKO_GAME_CODE);
        if (game == null) {
            throw new IllegalStateException("No running Plinko game found.");
        }

        if (stake <= 0) {
            throw new IllegalArgumentException("The bet amount must be greater than 0.");
        }
        if (stake < game.getMinBet() || stake > game.getMaxBet()) {
            throw new IllegalArgumentException("The bet must be from " + game.getMinBet() + " arrive " + game.getMaxBet());
        }

        long walletId = walletService.ensureWallet(userId);
        long balance = walletService.getAvailableBalance(walletId);
        if (balance < stake) {
            throw new IllegalStateException("Not enough chips");
        }

        List<Double> multipliers = multipliersFor(rows, risk, cfg);
        List<Integer> path = new ArrayList<>();
        int rights = 0;

        for (int i = 0; i < rows; i++) {
            int step = random.nextBoolean() ? 1 : 0;
            path.add(step);
            rights += step;
        }

        int bucketIndex = rights;
        double multiplier = multipliers.get(bucketIndex);
        long payout = Math.round(stake * multiplier);
        long net = payout - stake;

        long gameId = game.getId();
        long sessionId = 0L;
        long roundId = 0L;
        long betId = 0L;

        String outcomeJson = buildOutcomeJson(rows, risk, bucketIndex, multiplier, path, stake, payout, net);
        String rngSeed = "PLINKO:" + UUID.randomUUID();

        try {
            sessionId = historyRepository.createGameSession(userId, gameId);
            long roundNo = historyRepository.nextRoundNo(gameId);
            roundId = historyRepository.createRound(gameId, roundNo);
            ruleConfigService.snapshotRound(roundId, cfg);
            betId = historyRepository.createBet(roundId, userId, stake, "PLINKO_" + UUID.randomUUID());

            walletService.debit(walletId, "BET", stake, "BET", betId, "PLINKO_BET_" + betId);
            if (payout > 0) {
                walletService.credit(walletId, "WIN", payout, "ROUND", roundId, "PLINKO_WIN_" + roundId);
            }

            String selectionCode = "RISK_" + risk + "_ROWS_" + rows + "_BUCKET_" + bucketIndex;
            String resultStatus = payout > 0 ? "WIN" : "LOSE";
            historyRepository.createBetItem(betId, selectionCode, stake, BigDecimal.valueOf(multiplier), payout, resultStatus);
            historyRepository.settleBetAndRound(betId, roundId, outcomeJson);
            historyRepository.createGameResult(roundId, sha256Hex(outcomeJson), rngSeed);
        } catch (Exception ex) {
            try {
                historyRepository.cancelBetAndRound(betId, roundId, buildCancelOutcomeJson(rows, risk, stake, ex));
            } catch (Exception ignored) {
            }
            throw ex;
        } finally {
            try {
                historyRepository.endGameSession(sessionId);
            } catch (Exception ignored) {
            }
        }

        if (payout > 0) {
            leaderBoardService.rebuildDailyLeaderboardByPayout(PLINKO_GAME_CODE);
        }

        addRound(userId, new PlinkoRoundHistoryItem(
                roundId,
                rows,
                risk,
                bucketIndex,
                multiplier,
                stake,
                payout,
                net,
                LocalDateTime.now().format(TIME_FMT)
        ));

        long newBalance = walletService.getAvailableBalance(walletId);

        return new PlinkoStateResponse(
                newBalance,
                rows,
                risk,
                multipliers,
                path,
                bucketIndex,
                multiplier,
                stake,
                payout,
                net,
                loadRecentRounds(userId),
                cfg.payload()
        );
    }

    private List<PlinkoRoundHistoryItem> loadRecentRounds(long userId) {
        try {
            GameDetailDto game = gameRepository.findActiveGameByCode(PLINKO_GAME_CODE);
            if (game == null) {
                return new ArrayList<>(roundMemory.getOrDefault(userId, List.of()));
            }

            List<Object[]> rows = historyRepository.findRecentRounds(userId, game.getId(), HISTORY_LIMIT);
            List<PlinkoRoundHistoryItem> result = new ArrayList<>();
            for (Object[] r : rows) {
                long roundRef = r[0] == null ? 0L : ((Number) r[0]).longValue();
                int rowCount = r[1] == null ? DEFAULT_ROWS : ((Number) r[1]).intValue();
                String risk = r[2] == null ? DEFAULT_RISK : String.valueOf(r[2]);
                int bucketIndex = r[3] == null ? -1 : ((Number) r[3]).intValue();
                double multiplier = r[4] == null ? 0.0 : ((Number) r[4]).doubleValue();
                long stake = r[5] == null ? 0L : ((Number) r[5]).longValue();
                long payout = r[6] == null ? 0L : ((Number) r[6]).longValue();
                long net = r[7] == null ? 0L : ((Number) r[7]).longValue();
                String finishedAt = r[8] == null ? "" : String.valueOf(r[8]);
                result.add(new PlinkoRoundHistoryItem(roundRef, rowCount, risk, bucketIndex, multiplier, stake, payout, net, finishedAt));
            }
            return result;
        } catch (Exception ex) {
            return new ArrayList<>(roundMemory.getOrDefault(userId, List.of()));
        }
    }

    private void addRound(long userId, PlinkoRoundHistoryItem item) {
        roundMemory.compute(userId, (k, v) -> {
            List<PlinkoRoundHistoryItem> list = (v == null) ? new LinkedList<>() : new LinkedList<>(v);
            list.add(0, item);
            while (list.size() > HISTORY_LIMIT) {
                list.remove(list.size() - 1);
            }
            return list;
        });
    }

    private String normalizeRisk(String risk) {
        if (risk == null) return DEFAULT_RISK;
        return switch (risk.trim().toUpperCase(Locale.ROOT)) {
            case "LOW", "MEDIUM", "HIGH" -> risk.trim().toUpperCase(Locale.ROOT);
            default -> DEFAULT_RISK;
        };
    }

    private List<Double> multipliersFor(int rows, String risk) {
        return multipliersFor(rows, risk, ruleConfigService.load(PLINKO_GAME_CODE));
    }

    private List<Double> multipliersFor(int rows, String risk, MiniGameRuleConfigService.MiniRuleConfig cfg) {
        List<Double> fromDb = cfg.multiplierList(rows, risk);
        if (fromDb.size() == rows + 1) return fromDb;
        if (rows == 14) {
            return switch (risk) {
                case "LOW" -> fixed(8, 3, 1.5, 1.2, 1.1, 1, 0.8, 0.7, 0.8, 1, 1.1, 1.2, 1.5, 3, 8);
                case "HIGH" -> fixed(45, 9, 3.5, 1.8, 1.3, 0.8, 0.4, 0.2, 0.4, 0.8, 1.3, 1.8, 3.5, 9, 45);
                default -> fixed(18, 3.2, 1.6, 1.3, 1.2, 1.1, 1, 0.5, 1, 1.1, 1.2, 1.3, 1.6, 3.2, 18);
            };
        }

        return switch (risk) {
            case "LOW" -> interpolateBuckets(rows + 1, cfg.anchorList("LOW").isEmpty() ? new double[]{5.6, 3.2, 1.6, 1.2, 1.0, 0.9, 0.8} : toArray(cfg.anchorList("LOW")));
            case "HIGH" -> interpolateBuckets(rows + 1, cfg.anchorList("HIGH").isEmpty() ? new double[]{29.0, 9.0, 4.0, 1.8, 0.8, 0.4, 0.2} : toArray(cfg.anchorList("HIGH")));
            default -> interpolateBuckets(rows + 1, cfg.anchorList("MEDIUM").isEmpty() ? new double[]{13.0, 5.6, 2.4, 1.4, 1.0, 0.6, 0.3} : toArray(cfg.anchorList("MEDIUM")));
        };
    }

    private double[] toArray(List<Double> values) {
        double[] out = new double[values.size()];
        for (int i = 0; i < values.size(); i++) out[i] = values.get(i);
        return out;
    }

    private List<Double> fixed(double... values) {
        List<Double> result = new ArrayList<>(values.length);
        for (double value : values) {
            result.add(round2(value));
        }
        return result;
    }

    private List<Double> interpolateBuckets(int size, double[] anchor) {
        List<Double> result = new ArrayList<>(size);
        if (size <= 0) {
            return result;
        }

        double center = (size - 1) / 2.0;
        double maxDist = Math.max(center, 1.0);

        for (int i = 0; i < size; i++) {
            double normalized = Math.abs(i - center) / maxDist;
            double scaled = normalized * (anchor.length - 1);
            int left = (int) Math.floor(scaled);
            int right = Math.min(anchor.length - 1, left + 1);
            double ratio = scaled - left;
            double value = anchor[left] + (anchor[right] - anchor[left]) * ratio;
            result.add(round2(value));
        }

        return result;
    }

    private double round2(double value) {
        return BigDecimal.valueOf(value)
                .setScale(2, java.math.RoundingMode.HALF_UP)
                .doubleValue();
    }

    private String buildOutcomeJson(int rows,
                                    String risk,
                                    int bucketIndex,
                                    double multiplier,
                                    List<Integer> path,
                                    long stake,
                                    long payout,
                                    long net) {
        return "{" +
                "\"engine\":\"PLINKO_DT\"," +
                "\"status\":\"SETTLED\"," +
                "\"rows\":" + rows + ',' +
                "\"risk\":\"" + escapeJson(risk) + "\"," +
                "\"bucketIndex\":" + bucketIndex + ',' +
                "\"multiplier\":" + round2(multiplier) + ',' +
                "\"path\":\"" + escapeJson(path.toString()) + "\"," +
                "\"stake\":" + stake + ',' +
                "\"payout\":" + payout + ',' +
                "\"net\":" + net +
                '}';
    }

    private String buildCancelOutcomeJson(int rows, String risk, long stake, Exception ex) {
        return "{" +
                "\"engine\":\"PLINKO_DT\"," +
                "\"status\":\"CANCELED\"," +
                "\"rows\":" + rows + ',' +
                "\"risk\":\"" + escapeJson(risk) + "\"," +
                "\"stake\":" + stake + ',' +
                "\"note\":\"" + escapeJson(safeMessage(ex)) + "\"" +
                '}';
    }

    private String safeMessage(Exception ex) {
        String message = ex.getMessage();
        return (message == null || message.isBlank()) ? "System error" : message;
    }

    private String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(input.getBytes());
            StringBuilder sb = new StringBuilder();
            for (byte b : hash) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception ex) {
            return Integer.toHexString(input.hashCode());
        }
    }
}
