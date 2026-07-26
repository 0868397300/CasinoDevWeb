package sopvn.demo.game.service;


import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sopvn.demo.auth.session.AuthSession;
import sopvn.demo.core.service.WalletService;
import sopvn.demo.game.dto.GameInfo;
import sopvn.demo.game.dto.qc.QcSpinRequest;
import sopvn.demo.game.dto.qc.QcSpinResponse;
import sopvn.demo.game.repository.GameJdbcRepository;
import sopvn.demo.wallet.exception.InsufficientChipsException;
import sopvn.demo.gamedt.service.MiniGameRuleConfigService;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

/**
 * Quyết chiến (QC_01) - RNG slot simulation
 * - full active grid: 6×6×6×6×6 (all displayed cells are active and counted)
 * - Cascade (nổ)
 * - FreeSpins start at x8 for each spin
 */
@Service
public class QuyetChienRngService {

    private static final String GAME_CODE = "QC_01";

    private static final int COLS = 5;
    private static final int ROWS = 6;
    private static final int[] COL_HEIGHTS = new int[]{6, 6, 6, 6, 6};

    // Session keys
    private static final String SKEY_FS_REMAIN = "QC_FS_REMAIN";
    private static final String SKEY_FS_BET = "QC_FS_BET";   // locked bet
    private static final String SKEY_FS_MULT = "QC_FS_MULT"; // current displayed multiplier

    // Feature rules
    private static final int BUY_COST_X = 50;
    private static final long MIN_BET = 1L;
    private static final long MAX_BET = 40_000L;
    private static final int PAY_DIV = 10;
    private static final int FS_AWARD_3 = 10;
    private static final int FS_AWARD_4 = 15;
    private static final int FS_AWARD_5 = 20;
    private static final int MAX_MULT = 1024;
    private static final long MAX_WIN_X = 5000; // cap per spin result (simulation)
    private static final int MAX_CASCADES = 20;

    private final GameCatalogService gameCatalogService;
    private final GameJdbcRepository repo;
    private final WalletService walletService;
    private final MiniGameRuleConfigService ruleConfigService;

    private final ObjectMapper mapper = new ObjectMapper();

    public QuyetChienRngService(GameCatalogService gameCatalogService,
                                GameJdbcRepository repo,
                                WalletService walletService,
                                MiniGameRuleConfigService ruleConfigService) {
        this.gameCatalogService = gameCatalogService;
        this.repo = repo;
        this.walletService = walletService;
        this.ruleConfigService = ruleConfigService;
    }

    private enum OddsBias { HARD, NORMAL, EASY }

    // --- Symbols
    private enum Sym {
        A, K, Q, J,
        BANDIT, PISTOL, HAT, WHISKEY,
        GOLD, GEM, CACTUS, HORSE,
        WILD,
        SCATTER
    }

    private static final List<Sym> BASE_STRIP = buildStrip();

    private static final List<Sym> PAY_ORDER = List.of(
            Sym.GEM, Sym.BANDIT, Sym.GOLD, Sym.PISTOL, Sym.HORSE,
            Sym.HAT, Sym.WHISKEY, Sym.CACTUS,
            Sym.K, Sym.A, Sym.Q, Sym.J
    );

    private static List<Sym> buildStrip() {
        List<Sym> s = new ArrayList<>();
        add(s, Sym.A, 18);
        add(s, Sym.K, 18);
        add(s, Sym.Q, 18);
        add(s, Sym.J, 18);
        add(s, Sym.HAT, 10);
        add(s, Sym.WHISKEY, 10);
        add(s, Sym.PISTOL, 8);
        add(s, Sym.BANDIT, 8);
        add(s, Sym.GOLD, 8);
        add(s, Sym.GEM, 7);
        add(s, Sym.CACTUS, 10);
        add(s, Sym.HORSE, 8);
        add(s, Sym.WILD, 4);
        add(s, Sym.SCATTER, 3);
        return s;
    }

    private static void add(List<Sym> s, Sym sym, int n) {
        for (int i = 0; i < n; i++) s.add(sym);
    }

    /**
     * Coefficient table in tenths-of-bet for 3/4/5 matching columns.
     * If total matched symbols > 5, each extra symbol adds +1.0x bet.
     *
     * index:
     * 0 unused
     * 1 unused
     * 2 unused
     * 3 => mốc 3
     * 4 => mốc 4
     * 5 => mốc 5
     */
    private static final Map<Sym, int[]> PAY = buildPayMap();

    private static Map<Sym, int[]> buildPayMap() {
        Map<Sym, int[]> m = new LinkedHashMap<>();
        m.put(Sym.BANDIT,  new int[]{0, 0, 0, 8, 12, 18});
        m.put(Sym.PISTOL,  new int[]{0, 0, 0, 6, 9, 14});
        m.put(Sym.HAT,     new int[]{0, 0, 0, 4, 7, 11});
        m.put(Sym.WHISKEY, new int[]{0, 0, 0, 4, 7, 11});
        m.put(Sym.GOLD,    new int[]{0, 0, 0, 7, 11, 16});
        m.put(Sym.GEM,     new int[]{0, 0, 0, 9, 14, 21});
        m.put(Sym.CACTUS,  new int[]{0, 0, 0, 4, 6, 10});
        m.put(Sym.HORSE,   new int[]{0, 0, 0, 6, 9, 14});
        m.put(Sym.A,       new int[]{0, 0, 0, 2, 4, 6});
        m.put(Sym.K,       new int[]{0, 0, 0, 3, 5, 8});
        m.put(Sym.Q,       new int[]{0, 0, 0, 2, 4, 6});
        m.put(Sym.J,       new int[]{0, 0, 0, 1, 2, 4});
        return Collections.unmodifiableMap(m);
    }

    @Transactional
    public QcSpinResponse spin(QcSpinRequest req, HttpSession session) {
        Long userId = AuthSession.getUserId(session);
        if (userId == null) throw new IllegalStateException("UNAUTHENTICATED");

        GameInfo game = gameCatalogService.findByCode(GAME_CODE);
        if (game == null) {
            throw new IllegalArgumentException("Game not found: " + GAME_CODE);
        }

        MiniGameRuleConfigService.MiniRuleConfig dynamicCfg = ruleConfigService.loadForNewRound(GAME_CODE);
        long minBetCfg = dynamicCfg.longRule("minBet", MIN_BET);
        long maxBetCfg = dynamicCfg.longRule("maxBet", MAX_BET);
        int buyCostX = dynamicCfg.intRule("buyFeatureCostX", BUY_COST_X);
        int payDiv = dynamicCfg.intOdds("payDiv", PAY_DIV);
        double jackpotChance = dynamicCfg.doubleOdds("jackpotChance", 0.00025d);
        int maxMult = dynamicCfg.intRule("maxMultiplier", MAX_MULT);
        long maxWinX = dynamicCfg.longRule("maxWinX", MAX_WIN_X);
        int maxCascades = dynamicCfg.intRule("maxCascades", MAX_CASCADES);
        Map<Sym, int[]> payMap = dynamicPayMap(dynamicCfg.mapOdds("payTable"));

        long betReq = req != null ? req.bet() : 0;
        boolean buyFeature = req != null && req.buyFeature();

        int fsRemain = getInt(session, SKEY_FS_REMAIN, 0);
        boolean inFs = fsRemain > 0;
        Long lockedBet = getLongObj(session, SKEY_FS_BET);

        long betUsed;
        if (inFs) {
            if (lockedBet == null || lockedBet <= 0) {
                lockedBet = Math.max(minBetCfg, Math.min(maxBetCfg, Math.max(1, betReq)));
                session.setAttribute(SKEY_FS_BET, lockedBet);
            }
            betUsed = lockedBet;
            buyFeature = false;
        } else {
            betUsed = Math.max(minBetCfg, Math.min(maxBetCfg, Math.max(1, betReq)));
        }

        if (betUsed < minBetCfg || betUsed > maxBetCfg) {
            throw new IllegalArgumentException("Bet must be in [" + minBetCfg + ", " + maxBetCfg + "]");
        }

        long walletId = walletService.ensureWallet(userId);
        long available = walletService.getAvailableBalance(walletId);
        boolean purchaseSpin = buyFeature && !inFs;

        if (purchaseSpin) {
            long cost = safeMul(betUsed, buyCostX);
            if (available < cost) throw new InsufficientChipsException(cost, available);
        } else if (!inFs) {
            if (available < betUsed) throw new InsufficientChipsException(betUsed, available);
        }

        long roundId = repo.createRound(game.id(), dynamicCfg.source());
        long betId = repo.createBet(roundId, userId, betUsed);
        String spinRef = UUID.randomUUID().toString().replace("-", "");

        // Không dùng riêng betId/roundId làm idempotency key. History DB có thể
        // được restore/reset trong khi Core ledger vẫn giữ ID cũ, khiến debit bị
        // nhận nhầm là giao dịch đã chạy nhưng credit thắng vẫn được cộng.
        if (purchaseSpin) {
            long cost = safeMul(betUsed, buyCostX);
            walletService.debit(walletId, "BUY_FS", cost, "BET", betId,
                    "QC_BFS_" + userId + "_" + spinRef);
        } else if (!inFs) {
            walletService.debit(walletId, "BET", betUsed, "BET", betId,
                    "QC_BET_" + userId + "_" + spinRef);
        }

        long stakeForContribution = (!inFs && !purchaseSpin) ? betUsed : 0L;
        if (stakeForContribution > 0) {
            double rate = repo.getJackpotRate(game.id());
            long contrib = BigDecimal.valueOf(stakeForContribution)
                    .multiply(BigDecimal.valueOf(rate))
                    .setScale(0, RoundingMode.HALF_UP)
                    .longValue();
            if (contrib > 0) repo.addJackpotContribution(game.id(), contrib);
        }

        OddsBias bias = resolveBias(repo.findPrimaryRoleId(userId));
        SpinAttempt attempt = spinWithBias(betUsed, inFs, purchaseSpin, bias, payMap, payDiv, maxMult, maxWinX, maxCascades, jackpotChance);

        // Buy feature: chỉ dùng để vào vòng FS, không lấy win của entry spin
        if (purchaseSpin) {
            attempt = new SpinAttempt(
                    0L,
                    attempt.scatterInitial(),
                    attempt.finalGrid(),
                    List.of(),
                    false
            );
        }

        int addFs = awardByScatter(attempt.scatterInitial(), dynamicCfg);
        int freeAwarded = 0;

        if (purchaseSpin) {
            freeAwarded = FS_AWARD_3 + addFs;
            fsRemain = freeAwarded;
            session.setAttribute(SKEY_FS_REMAIN, fsRemain);
            session.setAttribute(SKEY_FS_BET, betUsed);
            session.setAttribute(SKEY_FS_MULT, dynamicCfg.intRule("freeSpinStartMultiplier", 8));
        } else if (!inFs) {
            freeAwarded = addFs;
            if (freeAwarded > 0) {
                fsRemain = freeAwarded;
                session.setAttribute(SKEY_FS_REMAIN, fsRemain);
                session.setAttribute(SKEY_FS_BET, betUsed);
                session.setAttribute(SKEY_FS_MULT, dynamicCfg.intRule("freeSpinStartMultiplier", 8));
            }
        } else {
            fsRemain = Math.max(0, fsRemain - 1);
            fsRemain += addFs;
            session.setAttribute(SKEY_FS_REMAIN, fsRemain);
            session.setAttribute(SKEY_FS_MULT, dynamicCfg.intRule("freeSpinStartMultiplier", 8));
        }

        if (getInt(session, SKEY_FS_REMAIN, 0) <= 0) {
            session.removeAttribute(SKEY_FS_REMAIN);
            session.removeAttribute(SKEY_FS_BET);
            session.removeAttribute(SKEY_FS_MULT);
        }

        long jackpotPool = repo.getJackpotPool(game.id());
        boolean jackpotHit = false;
        long jackpotWin = 0L;

        if (!inFs && !purchaseSpin && allowJackpot(attempt.jackpotCandidate(), bias)) {
            long carry = Math.max(0, (long) Math.floor(jackpotPool * 0.10));
            jackpotWin = Math.max(0, jackpotPool - carry);
            if (jackpotWin > 0) {
                jackpotHit = true;
                repo.jackpotWinAndCarryOver(game.id(), roundId, userId, jackpotWin, carry);
                jackpotPool = carry;
            }
        }

        long totalWinThisSpin = attempt.totalWin() + jackpotWin;

        if (attempt.totalWin() > 0) {
            walletService.credit(walletId, "WIN", attempt.totalWin(), "ROUND", roundId,
                    "QC_WIN_" + userId + "_" + spinRef);
        }
        if (jackpotWin > 0) {
            walletService.credit(walletId, "JACKPOT", jackpotWin, "ROUND", roundId,
                    "QC_JP_" + userId + "_" + spinRef);
        }

        repo.createBetItemDetailed(
                betId,
                "SPIN",
                purchaseSpin ? "BUY_FEATURE" : (inFs ? "FREE_SPIN" : "BASE_SPIN"),
                betUsed,
                1.000000,
                totalWinThisSpin,
                totalWinThisSpin > 0 ? "WIN" : "LOSE"
        );

        String outcomeJson;
        try {
            Map<String, Object> outcome = new LinkedHashMap<>();
            outcome.put("game", GAME_CODE);
            outcome.put("bet", betUsed);
            outcome.put("purchaseSpin", purchaseSpin);
            outcome.put("inFreeSpinsBefore", inFs);
            outcome.put("scatterInitial", attempt.scatterInitial());
            outcome.put("totalWin", totalWinThisSpin);
            outcome.put("baseWin", attempt.totalWin());
            outcome.put("jackpotWin", jackpotWin);
            outcome.put("freeSpinsRemaining", getInt(session, SKEY_FS_REMAIN, 0));
            outcome.put("multiplier", getInt(session, SKEY_FS_MULT, 1));
            outcome.put("grid", attempt.finalGrid());
            outcome.put("cascades", attempt.cascades());
            outcomeJson = mapper.writeValueAsString(outcome);
        } catch (Exception ex) {
            outcomeJson = "{\"game\":\"QC_01\"}";
        }

        repo.settleBetAndRound(betId, roundId, outcomeJson);

        long balanceAfter = walletService.getAvailableBalance(walletId);

        return new QcSpinResponse(
                GAME_CODE,
                betUsed,
                getInt(session, SKEY_FS_REMAIN, 0) > 0,
                getInt(session, SKEY_FS_REMAIN, 0),
                getLong(session, SKEY_FS_BET, 0),
                getInt(session, SKEY_FS_MULT, 1),
                totalWinThisSpin,
                balanceAfter,
                ROWS,
                COLS,
                COL_HEIGHTS,
                attempt.finalGrid(),
                attempt.cascades(),
                jackpotPool,
                jackpotHit,
                jackpotWin,
                dynamicCfg.payload()
        );
    }

    public Map<String, Object> state(HttpSession session) {
        Long userId = AuthSession.getUserId(session);
        if (userId == null) return Map.of("loggedIn", false);

        MiniGameRuleConfigService.MiniRuleConfig dynamicCfg = ruleConfigService.load(GAME_CODE);
        int fs = getInt(session, SKEY_FS_REMAIN, 0);
        long lockedBet = getLong(session, SKEY_FS_BET, 0);
        int mult = (fs > 0) ? getInt(session, SKEY_FS_MULT, dynamicCfg.intRule("freeSpinStartMultiplier", 8)) : 1;

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("loggedIn", true);
        out.put("gameCode", GAME_CODE);
        out.put("inFreeSpins", fs > 0);
        out.put("freeSpinsRemaining", fs);
        out.put("lockedBet", lockedBet);
        out.put("multiplier", mult);
        out.put("ruleConfig", dynamicCfg.payload());
        return out;
    }

    private OddsBias resolveBias(Long roleId) {
        if (roleId == null) return OddsBias.NORMAL;
        if (roleId == 1L) return OddsBias.HARD;
        if (roleId == 4L) return OddsBias.EASY;
        return OddsBias.NORMAL;
    }

    private SpinAttempt spinWithBias(long betUsed, boolean inFs, boolean purchaseSpin, OddsBias bias, Map<Sym, int[]> payMap, int payDiv, int maxMult, long maxWinX, int maxCascades, double jackpotChance) {
        SpinAttempt first = runSpinAttempt(betUsed, inFs, purchaseSpin, payMap, payDiv, maxMult, maxWinX, maxCascades, jackpotChance);
        if (bias == OddsBias.NORMAL) return first;

        SpinAttempt second = runSpinAttempt(betUsed, inFs, purchaseSpin, payMap, payDiv, maxMult, maxWinX, maxCascades, jackpotChance);
        long s1 = score(first, betUsed);
        long s2 = score(second, betUsed);

        return switch (bias) {
            case HARD -> (s1 <= s2) ? first : second;
            case EASY -> (s1 >= s2) ? first : second;
            default -> first;
        };
    }

    private long score(SpinAttempt attempt, long betUsed) {
        long score = Math.max(0L, attempt.totalWin());
        score += Math.max(0, awardByScatter(attempt.scatterInitial(), null)) * Math.max(1L, betUsed) * 4L;
        if (attempt.jackpotCandidate()) score += Math.max(1L, betUsed) * 500L;
        return score;
    }

    private boolean allowJackpot(boolean engineJackpotHit, OddsBias bias) {
        if (!engineJackpotHit) return false;
        double gate = switch (bias) {
            case HARD -> 0.55d;
            case EASY -> 1.00d;
            default -> 0.85d;
        };
        return Math.random() < gate;
    }

    private SpinAttempt runSpinAttempt(long betUsed, boolean inFs, boolean purchaseSpin, Map<Sym, int[]> payMap, int payDiv, int maxMult, long maxWinX, int maxCascades, double jackpotChance) {
        Random rng = new Random();
        Board b = new Board(ROWS, COLS, COL_HEIGHTS);
        b.fillRandom(rng);

        int scatterSeen = b.count(Sym.SCATTER);
        int mult = purchaseSpin ? 1 : (inFs ? Math.max(1, maxMult >= 8 ? 8 : maxMult) : 1);

        List<Map<String, Object>> cascadesOut = new ArrayList<>();
        long totalWinThisSpin = 0L;
        int cascades = 0;

        while (cascades++ < maxCascades) {
            String[][] gridBefore = b.toStringGrid();
            EvalResult er = b.evalWays(payMap);
            if (er.totalCoefUnits <= 0) break;

            long rawWinCash = safeMul(safeMul(er.totalCoefUnits, Math.max(1L, betUsed)), Math.max(1, mult));
            long winCash = rawWinCash / payDiv;
            if (er.totalCoefUnits > 0 && winCash <= 0) {
                winCash = 1L;
            }
            totalWinThisSpin += winCash;

            b.remove(er.removedSet);
            b.dropAndRefill(rng);
            scatterSeen = Math.max(scatterSeen, b.count(Sym.SCATTER));
            String[][] gridAfter = b.toStringGrid();

            Map<String, Object> c = new LinkedHashMap<>();
            c.put("coefUnits", er.totalCoefUnits);
            c.put("multiplier", mult);
            c.put("win", winCash);
            c.put("wins", er.wins);
            c.put("removed", er.removedPositions);
            c.put("gridBefore", gridBefore);
            c.put("gridAfter", gridAfter);
            cascadesOut.add(c);

            mult = Math.min(maxMult, mult * 2);

            long cap = safeMul(betUsed, maxWinX);
            if (totalWinThisSpin >= cap) {
                totalWinThisSpin = cap;
                break;
            }
        }

        scatterSeen = Math.max(scatterSeen, b.count(Sym.SCATTER));
        boolean jackpotCandidate = rng.nextDouble() < jackpotChance;
        return new SpinAttempt(
                totalWinThisSpin,
                scatterSeen,
                b.toStringGrid(),
                cascadesOut,
                jackpotCandidate
        );
    }

    private static int awardByScatter(int scatter, MiniGameRuleConfigService.MiniRuleConfig cfg) {
        if (scatter < 3) return 0;
        if (cfg != null) {
            Map<String, Object> awards = cfg.mapRule("scatterAwards");
            int v = MiniGameRuleConfigService.MiniRuleConfig.intValue(awards.get(String.valueOf(Math.min(5, scatter))), -1);
            if (v >= 0) return v;
        }
        if (scatter == 3) return FS_AWARD_3;
        if (scatter == 4) return FS_AWARD_4;
        return FS_AWARD_5;
    }

    private static long safeMul(long a, long b) {
        if (a == 0 || b == 0) return 0L;
        if (a > Long.MAX_VALUE / b) return Long.MAX_VALUE;
        return a * b;
    }

    private static int getInt(HttpSession s, String k, int d) {
        Object v = s.getAttribute(k);
        return (v instanceof Number n) ? n.intValue() : d;
    }

    private static long getLong(HttpSession s, String k, long d) {
        Object v = s.getAttribute(k);
        return (v instanceof Number n) ? n.longValue() : d;
    }

    private static Long getLongObj(HttpSession s, String k) {
        Object v = s.getAttribute(k);
        return (v instanceof Number n) ? n.longValue() : null;
    }

    private Map<Sym, int[]> dynamicPayMap(Map<String, Object> raw) {
        if (raw == null || raw.isEmpty()) return PAY;
        Map<Sym, int[]> out = new LinkedHashMap<>();
        for (Map.Entry<String, Object> e : raw.entrySet()) {
            try {
                Sym sym = Sym.valueOf(e.getKey());
                List<Integer> vals = MiniGameRuleConfigService.MiniRuleConfig.intList(e.getValue());
                if (vals.size() >= 6) {
                    int[] arr = new int[vals.size()];
                    for (int i = 0; i < vals.size(); i++) arr[i] = vals.get(i);
                    out.put(sym, arr);
                }
            } catch (Exception ignored) {}
        }
        return out.isEmpty() ? PAY : out;
    }

    private record SpinAttempt(
            long totalWin,
            int scatterInitial,
            String[][] finalGrid,
            List<Map<String, Object>> cascades,
            boolean jackpotCandidate
    ) {}

    private static class Board {
        private final int rows;
        private final int cols;
        private final int[] heights;
        private final Sym[][] g; // [rows][cols], top-to-bottom

        Board(int rows, int cols, int[] heights) {
            this.rows = rows;
            this.cols = cols;
            this.heights = heights.clone();
            this.g = new Sym[rows][cols];
        }

        boolean isActive(int r, int c) {
            int h = heights[c];
            int activeTop = rows - h;
            return r >= activeTop;
        }

        void fillRandom(Random rng) {
            for (int c = 0; c < cols; c++) {
                for (int r = 0; r < rows; r++) {
                    if (!isActive(r, c)) {
                        g[r][c] = null;
                        continue;
                    }
                    g[r][c] = BASE_STRIP.get(rng.nextInt(BASE_STRIP.size()));
                }
            }
        }

        int count(Sym s) {
            int n = 0;
            for (int c = 0; c < cols; c++) {
                for (int r = 0; r < rows; r++) {
                    if (g[r][c] == s) n++;
                }
            }
            return n;
        }

        String[][] toStringGrid() {
            String[][] out = new String[rows][cols];
            for (int r = 0; r < rows; r++) {
                for (int c = 0; c < cols; c++) {
                    out[r][c] = (g[r][c] == null) ? "" : g[r][c].name();
                }
            }
            return out;
        }

        EvalResult evalWays(Map<Sym, int[]> activePayMap) {
            long totalCoefUnits = 0L;
            Set<Long> removed = new HashSet<>();
            Set<Long> reserved = new HashSet<>();
            List<Map<String, Object>> wins = new ArrayList<>();

            for (Sym target : PAY_ORDER) {
                int[] counts = new int[cols];
                int len = 0;
                List<List<int[]>> posByCol = new ArrayList<>();

                for (int c = 0; c < cols; c++) {
                    List<int[]> pos = new ArrayList<>();

                    // ô đúng symbol
                    for (int r = 0; r < rows; r++) {
                        Sym s = g[r][c];
                        long key = key(r, c);
                        if (s == null || s == Sym.SCATTER || reserved.contains(key)) continue;
                        if (s == target) pos.add(new int[]{r, c});
                    }

                    // ô wild thay thế
                    for (int r = 0; r < rows; r++) {
                        Sym s = g[r][c];
                        long key = key(r, c);
                        if (s == null || s == Sym.SCATTER || reserved.contains(key)) continue;
                        if (s == Sym.WILD) pos.add(new int[]{r, c});
                    }

                    if (pos.isEmpty()) break;
                    counts[c] = pos.size();
                    posByCol.add(pos);
                    len++;
                }

                if (len < 3) continue;

                long ways = 1L;
                for (int i = 0; i < len; i++) {
                    ways = safeMul(ways, counts[i]);
                }

                Set<Long> thisRemoved = new HashSet<>();
                List<List<Integer>> flat = new ArrayList<>();
                for (int i = 0; i < len; i++) {
                    for (int[] p : posByCol.get(i)) {
                        long key = key(p[0], p[1]);
                        thisRemoved.add(key);
                        reserved.add(key);
                        flat.add(List.of(p[0], p[1]));
                    }
                }

                int totalHits = flat.size();
                int[] payArr = activePayMap.get(target);
                if (payArr == null) continue;
                int baseTenths = payArr[Math.min(len, Math.min(5, payArr.length - 1))];
                int coefTenths = baseTenths + Math.max(0, totalHits - 5) * 10;

                // ways × hệ số
                long coefUnits = safeMul(ways, coefTenths);
                totalCoefUnits += coefUnits;
                removed.addAll(thisRemoved);

                Map<String, Object> win = new LinkedHashMap<>();
                win.put("sym", target.name());
                win.put("len", len);
                win.put("ways", ways);
                win.put("hitCount", totalHits);
                win.put("coefTenths", coefTenths);
                win.put("coefUnits", coefUnits);
                win.put("positions", flat);
                wins.add(win);
            }

            List<List<Integer>> removedPositions = new ArrayList<>();
            for (Long k : removed) {
                removedPositions.add(List.of((int) (k >> 32), (int) (long) k));
            }

            return new EvalResult(totalCoefUnits, wins, removed, removedPositions);
        }

        void remove(Set<Long> removed) {
            for (Long k : removed) {
                int r = (int) (k >> 32);
                int c = (int) (long) k;
                if (r >= 0 && r < rows && c >= 0 && c < cols) {
                    g[r][c] = null;
                }
            }
        }

        void dropAndRefill(Random rng) {
            for (int c = 0; c < cols; c++) {
                List<Sym> stack = new ArrayList<>();
                for (int r = rows - 1; r >= 0; r--) {
                    if (!isActive(r, c)) continue;
                    if (g[r][c] != null) stack.add(g[r][c]);
                }

                int idx = 0;
                for (int r = rows - 1; r >= 0; r--) {
                    if (!isActive(r, c)) continue;
                    if (idx < stack.size()) {
                        g[r][c] = stack.get(idx++);
                    } else {
                        g[r][c] = BASE_STRIP.get(rng.nextInt(BASE_STRIP.size()));
                    }
                }

                for (int r = 0; r < rows; r++) {
                    if (!isActive(r, c)) g[r][c] = null;
                }
            }
        }

        private long key(int r, int c) {
            return (((long) r) << 32) | (c & 0xffffffffL);
        }
    }

    private static class EvalResult {
        final long totalCoefUnits;
        final List<Map<String, Object>> wins;
        final Set<Long> removedSet;
        final List<List<Integer>> removedPositions;

        EvalResult(long totalCoefUnits,
                   List<Map<String, Object>> wins,
                   Set<Long> removedSet,
                   List<List<Integer>> removedPositions) {
            this.totalCoefUnits = totalCoefUnits;
            this.wins = wins;
            this.removedSet = removedSet;
            this.removedPositions = removedPositions;
        }
    }
}