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
import tools.jackson.databind.ObjectMapper;

import java.util.*;

/**
 * Quyết chiến (QC_01) - RNG slot simulation
 * - 3600 ways: 6×5×6×5×4 (cột 1..5 active heights: 6,5,6,5,4)
 * - Cascade (nổ)
 * - FreeSpins with multiplier ladder CARRY across spins (Option A)
 */
@Service
public class QuyetChienRngService {

    private static final String GAME_CODE = "QC_01";

    private static final int COLS = 5;
    private static final int ROWS = 6;
    private static final int[] COL_HEIGHTS = new int[]{6, 5, 6, 5, 4};

    // Session keys
    private static final String SKEY_FS_REMAIN = "QC_FS_REMAIN";
    private static final String SKEY_FS_BET = "QC_FS_BET"; // locked bet
    private static final String SKEY_FS_MULT = "QC_FS_MULT"; // current ladder multiplier (carry)

    // Feature rules
    private static final int BUY_COST_X = 80;
    private static final int FS_AWARD_3 = 10;
    private static final int FS_AWARD_4 = 15;
    private static final int FS_AWARD_5 = 20;
    private static final int MAX_MULT = 1024;
    private static final long MAX_WIN_X = 5000; // cap per spin result (simulation)
    private static final int MAX_CASCADES = 20;

    private final GameCatalogService gameCatalogService;
    private final GameJdbcRepository repo;
    private final WalletService walletService;

    private final ObjectMapper mapper = new ObjectMapper();

    public QuyetChienRngService(GameCatalogService gameCatalogService, GameJdbcRepository repo, WalletService walletService) {
        this.gameCatalogService = gameCatalogService;
        this.repo = repo;
        this.walletService = walletService;
    }

    // --- Symbols (text-only placeholders)
    private enum Sym {
        A, K, Q, J,
        BANDIT, PISTOL, HAT, WHISKEY,
        WILD,
        SCATTER
    }

    private static final List<Sym> BASE_STRIP = buildStrip();

    private static List<Sym> buildStrip() {
        // Tweak weights for a "slot-like" feel
        List<Sym> s = new ArrayList<>();
        add(s, Sym.A, 18);
        add(s, Sym.K, 18);
        add(s, Sym.Q, 18);
        add(s, Sym.J, 18);
        add(s, Sym.HAT, 10);
        add(s, Sym.WHISKEY, 10);
        add(s, Sym.PISTOL, 8);
        add(s, Sym.BANDIT, 8);
        add(s, Sym.WILD, 4);
        add(s, Sym.SCATTER, 3);
        return s;
    }

    private static void add(List<Sym> s, Sym sym, int n) {
        for (int i = 0; i < n; i++) s.add(sym);
    }

    // payouts are "x bet" for 3/4/5 in consecutive columns from left (ways)
    private static final Map<Sym, int[]> PAY = Map.of(
            Sym.BANDIT, new int[]{0, 0, 8, 20, 30},
            Sym.PISTOL, new int[]{0, 0, 5, 15, 20},
            Sym.HAT, new int[]{0, 0, 3, 10, 15},
            Sym.WHISKEY, new int[]{0, 0, 3, 10, 15},
            Sym.A, new int[]{0, 0, 2, 4, 6},
            Sym.K, new int[]{0, 0, 2, 4, 6},
            Sym.Q, new int[]{0, 0, 1, 2, 4},
            Sym.J, new int[]{0, 0, 1, 2, 4}
    );

    // --- Public API
    @Transactional
    public QcSpinResponse spin(QcSpinRequest req, HttpSession session) {
        Long userId = AuthSession.getUserId(session);
        if (userId == null) throw new IllegalStateException("UNAUTHENTICATED");

        GameInfo game = gameCatalogService.findByCode(GAME_CODE);
        if (game == null) throw new IllegalArgumentException("Game not found: " + GAME_CODE);

        long betReq = req != null ? req.bet() : 0;
        boolean buyFeature = req != null && req.buyFeature();

        // Session state
        int fsRemain = getInt(session, SKEY_FS_REMAIN, 0);
        boolean inFs = fsRemain > 0;
        Long lockedBet = getLongObj(session, SKEY_FS_BET);

        // Enforce bet lock during FreeSpins
        long betUsed;
        if (inFs) {
            if (lockedBet == null || lockedBet <= 0) {
                // Defensive: lock to request bet once if session got corrupted
                lockedBet = Math.max(game.minBet(), Math.min(game.maxBet(), Math.max(1, betReq)));
                session.setAttribute(SKEY_FS_BET, lockedBet);
            }
            betUsed = lockedBet;
            buyFeature = false; // can't buy while in FS
        } else {
            betUsed = Math.max(1, betReq);
        }

        // Bounds
        if (betUsed < game.minBet() || betUsed > game.maxBet()) {
            throw new IllegalArgumentException("Bet must be in [" + game.minBet() + ", " + game.maxBet() + "]");
        }

        long walletId = walletService.ensureWallet(userId);
        long available = walletService.getAvailableBalance(walletId);

        boolean purchaseSpin = buyFeature && !inFs;

        // Balance checks
        if (purchaseSpin) {
            long cost = safeMul(betUsed, BUY_COST_X);
            if (available < cost) throw new InsufficientChipsException(cost, available);
        } else if (!inFs) {
            if (available < betUsed) throw new InsufficientChipsException(betUsed, available);
        }

        // Round + bet for audit (even FreeSpins use the same bet value as stake record)
        long roundId = repo.createRound(game.id());
        long betId = repo.createBet(roundId, userId, betUsed);

        // Ledger debit
        if (purchaseSpin) {
            long cost = safeMul(betUsed, BUY_COST_X);
            walletService.debit(walletId, "BUY_FS", cost, "BET", betId, "QC_BFS_" + betId);
        } else if (!inFs) {
            walletService.debit(walletId, "BET", betUsed, "BET", betId, "QC_BET_" + betId);
        }

        // --- Spin engine
        Random rng = new Random();
        Board b = new Board(ROWS, COLS, COL_HEIGHTS);
        b.fillRandom(rng);

        // IMPORTANT: scatter count should be from the initial board BEFORE cascades
        int scatterInitial = b.count(Sym.SCATTER);

        // Multiplier logic
        int multForThisSpin = inFs ? 8 : 1;

        // Option B: in FreeSpins, multiplier always starts from x8 for each spin
        if (inFs) {
            setInt(session, SKEY_FS_MULT, 8);
        } else {
            setInt(session, SKEY_FS_MULT, 1);
        }

        // Purchase spin always uses x1 and does NOT carry its ladder into FS
        if (purchaseSpin) {
            multForThisSpin = 1;
        }

        List<Map<String, Object>> cascadesOut = new ArrayList<>();
        long totalWinThisSpin = 0;

        int cascades = 0;
        int mult = multForThisSpin;

        while (cascades++ < MAX_CASCADES) {
            EvalResult er = b.evalWays();
            if (er.totalWinX <= 0) break;

            long winCash = safeMul(er.totalWinX, betUsed);
            winCash = safeMul(winCash, mult);

            totalWinThisSpin += winCash;

            Map<String, Object> c = new LinkedHashMap<>();
            c.put("waysWinX", er.totalWinX);
            c.put("multiplier", mult);
            c.put("win", winCash);
            c.put("wins", er.wins);
            c.put("removed", er.removedPositions);
            cascadesOut.add(c);

            b.remove(er.removedSet);
            b.dropAndRefill(rng);

            // next cascade multiplier doubles
            mult = Math.min(MAX_MULT, mult * 2);

            // cap
            long cap = safeMul(betUsed, MAX_WIN_X);
            if (totalWinThisSpin >= cap) {
                totalWinThisSpin = cap;
                break;
            }
        }

        // FreeSpins awarding
        int addFs = awardByScatter(scatterInitial);

        int freeAwarded = 0;
        if (purchaseSpin) {
            // After purchase spin, enter FS with base award (10) + any scatter award
            freeAwarded = FS_AWARD_3 + addFs;
            fsRemain = freeAwarded;
            session.setAttribute(SKEY_FS_REMAIN, fsRemain);
            session.setAttribute(SKEY_FS_BET, betUsed);
            // FS starts at x1
            session.setAttribute(SKEY_FS_MULT, 8);
        } else if (!inFs) {
            // Base spin can trigger FS
            freeAwarded = addFs;
            if (freeAwarded > 0) {
                fsRemain = freeAwarded;
                session.setAttribute(SKEY_FS_REMAIN, fsRemain);
                session.setAttribute(SKEY_FS_BET, betUsed);
                // FS starts at x1
                session.setAttribute(SKEY_FS_MULT, 8);
            }
        } else {
            // In FS: consume 1, then retrigger
            fsRemain = Math.max(0, fsRemain - 1);
            fsRemain += addFs;
            session.setAttribute(SKEY_FS_REMAIN, fsRemain);

            // Option B: FreeSpins multiplier does NOT carry across spins; always reset to x8
            session.setAttribute(SKEY_FS_MULT, 8);
        }

        // FS end -> unlock bet + reset mult
        if (getInt(session, SKEY_FS_REMAIN, 0) <= 0) {
            session.removeAttribute(SKEY_FS_REMAIN);
            session.removeAttribute(SKEY_FS_BET);
            session.removeAttribute(SKEY_FS_MULT);
        }

        // Credit win
        if (totalWinThisSpin > 0) {
            walletService.credit(walletId, "WIN", totalWinThisSpin, "ROUND", roundId, "QC_WIN_" + roundId);
        }

        // settle bet (audit)
        repo.createBetItemDetailed(
                betId,
                "SPIN",
                purchaseSpin ? "BUY_FEATURE" : (inFs ? "FREE_SPIN" : "BASE_SPIN"),
                betUsed,
                1.000000,
                totalWinThisSpin,
                totalWinThisSpin > 0 ? "WIN" : "LOSE"
        );

        // richer outcome_json for history
        String outcomeJson;
        try {
            Map<String, Object> outcome = new LinkedHashMap<>();
            outcome.put("game", GAME_CODE);
            outcome.put("bet", betUsed);
            outcome.put("purchaseSpin", purchaseSpin);
            outcome.put("inFreeSpinsBefore", inFs);
            outcome.put("scatterInitial", scatterInitial);
            outcome.put("totalWin", totalWinThisSpin);
            outcome.put("freeSpinsRemaining", getInt(session, SKEY_FS_REMAIN, 0));
            outcome.put("multiplier", getInt(session, SKEY_FS_MULT, 1));
            outcome.put("grid", b.toStringGrid());
            outcome.put("cascades", cascadesOut);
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
                b.toStringGrid(),
                cascadesOut
        );
    }

    public Map<String, Object> state(HttpSession session) {
        Long userId = AuthSession.getUserId(session);
        if (userId == null) return Map.of("loggedIn", false);

        int fs = getInt(session, SKEY_FS_REMAIN, 0);
        long lockedBet = getLong(session, SKEY_FS_BET, 0);
        int mult = (fs > 0) ? getInt(session, SKEY_FS_MULT, 8) : 1;

        return new LinkedHashMap<>() {{
            put("loggedIn", true);
            put("gameCode", GAME_CODE);
            put("inFreeSpins", fs > 0);
            put("freeSpinsRemaining", fs);
            put("lockedBet", lockedBet);
            put("multiplier", mult);
        }};
    }

    // --- Engine helpers
    private static int awardByScatter(int scatter) {
        if (scatter < 3) return 0;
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

    private static void setInt(HttpSession s, String k, int v) {
        s.setAttribute(k, v);
    }

    private static long getLong(HttpSession s, String k, long d) {
        Object v = s.getAttribute(k);
        return (v instanceof Number n) ? n.longValue() : d;
    }

    private static Long getLongObj(HttpSession s, String k) {
        Object v = s.getAttribute(k);
        return (v instanceof Number n) ? n.longValue() : null;
    }

    // --- Board + evaluation
    private static class Board {
        private final int rows, cols;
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

        EvalResult evalWays() {
            long totalWinX = 0;
            Set<Long> removed = new HashSet<>();
            List<Map<String, Object>> wins = new ArrayList<>();

            for (Sym target : PAY.keySet()) {
                int[] counts = new int[cols];
                int len = 0;
                List<List<int[]>> posByCol = new ArrayList<>();

                for (int c = 0; c < cols; c++) {
                    List<int[]> pos = new ArrayList<>();
                    for (int r = 0; r < rows; r++) {
                        Sym s = g[r][c];
                        if (s == null) continue;
                        if (s == Sym.SCATTER) continue;
                        if (s == target || s == Sym.WILD) pos.add(new int[]{r, c});
                    }
                    if (pos.isEmpty()) break;
                    counts[c] = pos.size();
                    posByCol.add(pos);
                    len++;
                }

                if (len >= 3) {
                    long ways = 1;
                    for (int i = 0; i < len; i++) ways = safeMul(ways, counts[i]);

                    int[] payArr = PAY.get(target);
                    int payX = payArr[Math.min(len, 5) - 1];
                    long winX = safeMul(ways, payX);
                    totalWinX += winX;

                    Set<Long> thisRemoved = new HashSet<>();
                    List<int[]> flat = new ArrayList<>();
                    for (int i = 0; i < len; i++) {
                        for (int[] p : posByCol.get(i)) {
                            long key = (((long) p[0]) << 32) | (p[1] & 0xffffffffL);
                            thisRemoved.add(key);
                            flat.add(p);
                        }
                    }
                    removed.addAll(thisRemoved);

                    Map<String, Object> win = new LinkedHashMap<>();
                    win.put("sym", target.name());
                    win.put("len", len);
                    win.put("ways", ways);
                    win.put("payX", payX);
                    win.put("winX", winX);
                    win.put("positions", flat);
                    wins.add(win);
                }
            }

            List<List<Integer>> removedPositions = new ArrayList<>();
            for (Long k : removed) {
                removedPositions.add(List.of((int) (k >> 32), (int) (long) k));
            }

            return new EvalResult(totalWinX, wins, removed, removedPositions);
        }

        void remove(Set<Long> removed) {
            for (Long k : removed) {
                int r = (int) (k >> 32);
                int c = (int) (long) k;
                if (r >= 0 && r < rows && c >= 0 && c < cols) g[r][c] = null;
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
    }

    private static class EvalResult {
        final long totalWinX;
        final List<Map<String, Object>> wins;
        final Set<Long> removedSet;
        final List<List<Integer>> removedPositions;

        EvalResult(long totalWinX, List<Map<String, Object>> wins, Set<Long> removedSet, List<List<Integer>> removedPositions) {
            this.totalWinX = totalWinX;
            this.wins = wins;
            this.removedSet = removedSet;
            this.removedPositions = removedPositions;
        }
    }
}