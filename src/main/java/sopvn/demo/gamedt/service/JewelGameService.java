package sopvn.demo.gamedt.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sopvn.demo.core.service.WalletService;
import sopvn.demo.gamedt.dto.jewel.JewelStartRequest;
import sopvn.demo.gamedt.dto.jewel.JewelStateResponse;
import sopvn.demo.gamedt.repository.JewelHistoryRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class JewelGameService {

    private static final String GAME_CODE = "JEWEL_DT_01";

    private final WalletService walletService;
    private final JdbcTemplate jdbcTemplate;
    private final JewelHistoryRepository historyRepository;
    private final MiniGameRuleConfigService ruleConfigService;

    private final Map<Long, JewelSession> sessions = new ConcurrentHashMap<>();
    private final Random random = new Random();

    public JewelGameService(WalletService walletService,
                            JdbcTemplate jdbcTemplate,
                            JewelHistoryRepository historyRepository,
                            MiniGameRuleConfigService ruleConfigService) {
        this.walletService = walletService;
        this.jdbcTemplate = jdbcTemplate;
        this.historyRepository = historyRepository;
        this.ruleConfigService = ruleConfigService;
    }

    public JewelStateResponse state(long userId) {
        return toResponse(userId, sessions.get(userId), "Ready.");
    }

    @Transactional
    public JewelStateResponse start(long userId, JewelStartRequest req) {
        MiniGameRuleConfigService.MiniRuleConfig cfg = ruleConfigService.loadForNewRound(GAME_CODE);
        long bet = req.getBet();
        long minBet = Math.max(1, cfg.longRule("minBet", 10));

        if (bet < minBet) {
            throw new IllegalArgumentException("Minimum bet is " + minBet + ".");
        }

        long walletId = walletService.ensureWallet(userId);
        long balance = walletService.getAvailableBalance(walletId);

        if (balance < bet) {
            throw new IllegalArgumentException("Insufficient chips.");
        }

        long gameId = gameId();
        String requestRef = UUID.randomUUID().toString().replace("-", "");

        JewelSession s = new JewelSession();
        s.walletId = walletId;
        s.gameId = gameId;
        s.bet = bet;
        s.active = true;
        s.ended = false;
        s.lost = false;
        s.clicks = 0;
        s.multiplier = BigDecimal.ONE;
        s.currentWin = bet;
        s.breakChance = 0;
        s.ruleConfig = cfg;

        // Write History successfully before deducting CHIP. The two data sources cannot
        // participate in the same local transaction, so this order avoids the case where
        // a History constraint fails after the player's chips have already been deducted.
        try {
            s.sessionId = historyRepository.createGameSession(userId, gameId);
            s.roundId = historyRepository.createRound(gameId);
            ruleConfigService.snapshotRound(s.roundId, cfg);
            s.betId = historyRepository.createBet(
                    s.roundId,
                    userId,
                    bet,
                    "JEWEL_REQ_" + userId + "_" + requestRef
            );

            walletService.debit(
                    walletId,
                    "BET",
                    bet,
                    "JEWEL",
                    s.betId,
                    "JEWEL_BET_" + userId + "_" + requestRef
            );
        } catch (RuntimeException ex) {
            try {
                historyRepository.cancelBetAndRound(
                        s.betId,
                        s.roundId,
                        "{\"status\":\"CANCELED\",\"reason\":\"START_FAILED\"}"
                );
                historyRepository.endGameSession(s.sessionId);
            } catch (Exception ignored) {
                // Keep the original error so the API returns the correct reason to the client.
            }
            throw ex;
        }

        sessions.put(userId, s);
        return toResponse(userId, s, "Jewel mining started.");
    }

    @Transactional
    public JewelStateResponse click(long userId) {
        JewelSession s = sessions.get(userId);

        if (s == null || !s.active) {
            throw new IllegalArgumentException("No active round.");
        }

        s.clicks++;
        MiniGameRuleConfigService.MiniRuleConfig cfg = s.ruleConfig == null ? ruleConfigService.load(GAME_CODE) : s.ruleConfig;
        s.multiplier = multiplier(s.clicks, cfg);
        s.currentWin = BigDecimal.valueOf(s.bet)
                .multiply(s.multiplier)
                .setScale(0, RoundingMode.DOWN)
                .longValue();

        s.breakChance = breakChance(s.clicks, s.multiplier, cfg);

        if (random.nextDouble() < s.breakChance) {
            s.active = false;
            s.ended = true;
            s.lost = true;
            s.currentWin = 0;

            saveFinalHistory(userId, s, "LOSE", "BROKEN", BigDecimal.ZERO, 0, "LOSE");

            return toResponse(userId, s, "The rock broke! You lost.");
        }

        return toResponse(userId, s, "Mining successful. You can cash out.");
    }

    @Transactional
    public JewelStateResponse cashout(long userId) {
        JewelSession s = sessions.get(userId);

        if (s == null || !s.active) {
            throw new IllegalArgumentException("No round to stop.");
        }

        if (s.clicks <= 0) {
            throw new IllegalArgumentException("You must mine at least once before cashing out.");
        }

        walletService.credit(
                s.walletId,
                "WIN",
                s.currentWin,
                "JEWEL",
                System.nanoTime(),
                "JEWEL_CASHOUT_" + userId + "_" + System.nanoTime()
        );

        s.active = false;
        s.ended = true;
        s.lost = false;

        saveFinalHistory(userId, s, "CASHOUT", "CASHOUT", s.multiplier, s.currentWin, "WIN");

        return toResponse(userId, s, "Cashout successful.");
    }

    private void saveFinalHistory(long userId,
                                  JewelSession s,
                                  String status,
                                  String selectionCode,
                                  BigDecimal odds,
                                  long payout,
                                  String resultStatus) {
        historyRepository.createBetItem(
                s.betId,
                selectionCode,
                s.bet,
                odds,
                payout,
                resultStatus
        );

        String outcomeJson = outcomeJson(s, status);
        historyRepository.settleBetAndRound(s.betId, s.roundId, outcomeJson);
        historyRepository.createGameResult(s.roundId, sha256(outcomeJson), "JEWEL_" + s.roundId);
        historyRepository.endGameSession(s.sessionId);
    }

    private JewelStateResponse toResponse(long userId, JewelSession s, String msg) {
        long walletId = walletService.ensureWallet(userId);
        long gameId = gameId();

        MiniGameRuleConfigService.MiniRuleConfig cfg = s != null && s.ruleConfig != null
                ? s.ruleConfig
                : ruleConfigService.load(GAME_CODE);
        JewelStateResponse r = new JewelStateResponse();
        r.setRuleConfig(cfg.payload());
        r.setChipBalance(walletService.getAvailableBalance(walletId));
        r.setMessage(msg);
        r.setRecentRounds(safeRecentRounds(userId, gameId));

        if (s == null) {
            r.setActive(false);
            r.setEnded(false);
            r.setLost(false);
            r.setBet(100);
            r.setClicks(0);
            r.setMultiplier(BigDecimal.ONE);
            r.setCurrentWin(0);
            r.setBreakChance(0);
            return r;
        }

        r.setActive(s.active);
        r.setEnded(s.ended);
        r.setLost(s.lost);
        r.setBet(s.bet);
        r.setClicks(s.clicks);
        r.setMultiplier(s.multiplier);
        r.setCurrentWin(s.currentWin);
        r.setBreakChance(s.breakChance);

        return r;
    }
    
    private List<Map<String, Object>> safeRecentRounds(long userId, long gameId) {
        try {
            return mapRecent(historyRepository.findRecentRounds(userId, gameId, 20));
        } catch (RuntimeException ex) {
            // History is only for secondary display.
            // Do not let History lock/timeout errors break START/CLICK/CASHOUT.
            return new ArrayList<>();
        }
    }

    private List<Map<String, Object>> mapRecent(List<Object[]> rows) {
        List<Map<String, Object>> list = new ArrayList<>();

        for (Object[] row : rows) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("roundRef", row[0]);
            m.put("clicks", row[1]);
            m.put("multiplier", row[2]);
            m.put("breakChance", row[3]);
            m.put("stake", row[4]);
            m.put("payout", row[5]);
            m.put("net", row[6]);
            m.put("status", row[7]);
            m.put("finishedAt", row[8]);
            list.add(m);
        }

        return list;
    }

    private BigDecimal multiplier(int clicks) {
        return multiplier(clicks, ruleConfigService.load(GAME_CODE));
    }

    private BigDecimal multiplier(int clicks, MiniGameRuleConfigService.MiniRuleConfig cfg) {
        BigDecimal result;

        if (clicks <= 10) {
            result = BigDecimal.ONE.add(BigDecimal.valueOf(clicks).multiply(cfg.decimalOdds("stage1Step", new BigDecimal("0.01"))));
        } else if (clicks <= 99) {
            result = cfg.decimalOdds("stage2Base", new BigDecimal("1.10"))
                    .add(BigDecimal.valueOf(clicks - 10).multiply(cfg.decimalOdds("stage2Step", new BigDecimal("0.10"))));
        } else if (clicks <= 189) {
            result = cfg.decimalOdds("stage3Base", new BigDecimal("10.00"))
                    .add(BigDecimal.valueOf(clicks - 99).multiply(cfg.decimalOdds("stage3Step", new BigDecimal("1.00"))));
        } else {
            result = cfg.decimalOdds("stage4Base", new BigDecimal("100.00"))
                    .add(BigDecimal.valueOf(clicks - 189).multiply(cfg.decimalOdds("stage4Step", new BigDecimal("10.00"))));
        }

        BigDecimal maxMultiplier = cfg.decimalOdds("maxMultiplier", new BigDecimal("1000.00"));
        if (result.compareTo(maxMultiplier) > 0) {
            result = maxMultiplier;
        }

        return result.setScale(2, RoundingMode.DOWN);
    }

    private double breakChance(int clicks, BigDecimal multiplier) {
        return breakChance(clicks, multiplier, ruleConfigService.load(GAME_CODE));
    }

    private double breakChance(int clicks, BigDecimal multiplier, MiniGameRuleConfigService.MiniRuleConfig cfg) {
        double x = multiplier.doubleValue();

        if (x >= 500) return cfg.doubleOdds("riskAt500", 0.90);
        if (x >= 100) return cfg.doubleOdds("riskAt100", 0.75);
        if (x >= 10) return cfg.doubleOdds("riskAt10", 0.60);

        if (clicks <= 10) {
            return cfg.doubleOdds("riskBaseStage1", 0.03) + (clicks * cfg.doubleOdds("riskStepStage1", 0.005));
        }

        if (clicks <= 30) {
            return cfg.doubleOdds("riskBaseStage2", 0.10) + ((clicks - 10) * cfg.doubleOdds("riskStepStage2", 0.006));
        }

        if (clicks <= 60) {
            return cfg.doubleOdds("riskBaseStage3", 0.25) + ((clicks - 30) * cfg.doubleOdds("riskStepStage3", 0.0043));
        }

        if (clicks <= 99) {
            return cfg.doubleOdds("riskBaseStage4", 0.42) + ((clicks - 60) * cfg.doubleOdds("riskStepStage4", 0.0033));
        }

        return cfg.doubleOdds("riskAfter99", 0.60);
    }

    private long gameId() {
        Long id = jdbcTemplate.queryForObject(
                "SELECT id FROM game.games WHERE code = ?",
                Long.class,
                GAME_CODE
        );

        if (id == null) {
            throw new IllegalStateException("Game not found: " + GAME_CODE + " in Core DB.");
        }

        return id;
    }

    private String outcomeJson(JewelSession s, String status) {
        return "{"
                + "\"status\":\"" + status + "\","
                + "\"bet\":" + s.bet + ","
                + "\"clicks\":" + s.clicks + ","
                + "\"multiplier\":" + s.multiplier + ","
                + "\"currentWin\":" + s.currentWin + ","
                + "\"breakChance\":" + s.breakChance
                + "}";
    }

    private String sha256(String text) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(text.getBytes(StandardCharsets.UTF_8));

            StringBuilder sb = new StringBuilder();
            for (byte b : hash) {
                sb.append(String.format("%02x", b));
            }

            return sb.toString();
        } catch (Exception e) {
            return UUID.randomUUID().toString().replace("-", "");
        }
    }

    private static class JewelSession {
        long walletId;
        long gameId;
        long sessionId;
        long roundId;
        long betId;
        long bet;
        int clicks;
        boolean active;
        boolean ended;
        boolean lost;
        BigDecimal multiplier = BigDecimal.ONE;
        long currentWin;
        double breakChance;
        MiniGameRuleConfigService.MiniRuleConfig ruleConfig;
    }
}