package sopvn.demo.game.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.util.*;

/**
 * Mahjong-ways-style cascading slots engine (simulation).
 *
 * Implemented mechanics:
 * - 5 reels x 5 rows (fixed 3,125 ways)
 * - Wild substitutes for all symbols except Scatter
 * - Scatter triggers Free Spins
 * - Cascading: explode winning symbols -> drop -> re-evaluate
 * - Multiplier ladder:
 *    Base:  x1 -> x2 -> x3 -> x5
 *    FS:    x2 -> x4 -> x6 -> x10
 * - Golden positions:
 *    In base game, random gold appears on reels 2..4.
 *    If a gold position participates in any win, it becomes a "wild-lock" (next landing becomes Wild).
 *    In free spins, reel 3 is always gold.
 *
 * NOTE: This is a simulation for a capstone project (no real money).
 */
public class SlotsMahjongEngine {

    public static final int REELS = 5;
    public static final int ROWS = 5;
    public static final int WAYS = 3125; // fixed for 5x5

    public static final String WILD = "WILD";
    public static final String SCATTER = "SCATTER";

    private final SecureRandom rnd = new SecureRandom();

    // Paytable coefficients in tenths of bet.
    // Example: 4 -> 0.4x bet, 10 -> 1.0x bet.
    // If total matched symbols > 5, each extra symbol adds +1.0x bet.
    private final Map<String, int[]> paytable = Map.of(
            "FA",    new int[]{0,0,0,9,14,20},
            "ZH",    new int[]{0,0,0,8,12,17},
            "WAN",   new int[]{0,0,0,5,8,12},
            "BAM3",  new int[]{0,0,0,4,7,11},
            "DOT2",  new int[]{0,0,0,1,2,4},
            "FRAME", new int[]{0,0,0,7,11,16},
            "DOT5",  new int[]{0,0,0,4,6,10},
            "DOT3",  new int[]{0,0,0,3,5,8},
            "BAM1",  new int[]{0,0,0,2,3,5},
            WILD,     new int[]{0,0,0,10,16,24}
    );

    // Scatter also pays in tenths of bet and triggers Free Spins.
    private final Map<Integer, Integer> scatterPayOnTotalBet = Map.of(
            3, 4,
            4, 10,
            5, 20
    );

    // Weighted symbol bag (base game). Wild/scatter are rarer.
    private final List<String> symbolBag = buildBag();

    private List<String> buildBag() {
        List<String> bag = new ArrayList<>();
        add(bag, "FA", 7);
        add(bag, "ZH", 8);
        add(bag, "WAN", 10);
        add(bag, "BAM3", 11);
        add(bag, "DOT2", 13);
        add(bag, "FRAME", 10);
        add(bag, "DOT5", 14);
        add(bag, "DOT3", 16);
        add(bag, "BAM1", 18);
        add(bag, WILD, 3);
        add(bag, SCATTER, 2);
        return Collections.unmodifiableList(bag);
    }

    private void add(List<String> bag, String s, int w) {
        for (int i = 0; i < w; i++) bag.add(s);
    }

    public record SpinResult(
            long totalWin,
            int freeSpinsAwarded,
            List<Map<String, Object>> steps,
            Map<String, Object> publicOutcome,
            boolean jackpotHit
    ) {}

    
    public SpinResult spin(long totalBet, boolean isFreeSpin) {
        return spin(totalBet, isFreeSpin, false);
    }

    /**
     * @param isPurchaseSpin true when the player bought Scatter and this is the "entry spin":
     *                       - does NOT debit bet (handled by service)
     *                       - uses base multiplier ladder (x1..)
     *                       - has a higher chance to show 3+ Scatter symbols
     */
    public SpinResult spin(long totalBet, boolean isFreeSpin, boolean isPurchaseSpin) {
        if (totalBet <= 0) throw new IllegalArgumentException("Bet must be > 0");

        // Payout scaling: win = bet * coefficient × multiplier / 10
        // coefficients are stored in tenths-of-bet units.
        final long PAY_DIVISOR = 10L;

        // Golden overlay state: 0 none, 1 gold, 2 wild-lock (if a gold position won previously)
        int[][] gold = new int[REELS][ROWS];

        if (!isFreeSpin) {
            // base: some random gold on reels 2..4 (index 1..3)
            for (int r = 1; r <= 3; r++) {
                for (int y = 0; y < ROWS; y++) {
                    if (rnd.nextDouble() < 0.08) gold[r][y] = 1;
                }
            }
        } else {
            // Free spins: reel 3 (index 2) is always gold
            for (int y = 0; y < ROWS; y++) gold[2][y] = 1;
        }

        // Initial grid
        String[][] grid = new String[REELS][ROWS];
        fill(grid, gold);

        // Buy Scatter entry spin: bias Scatter appearance, but keep it probabilistic (not guaranteed)
        if (isPurchaseSpin && rnd.nextDouble() < 0.55) {
            // Force at least 3 scatters, with small chance to be 4-5
            int target = 3 + rnd.nextInt(3); // 3..5
            Set<Integer> picks = new HashSet<>();
            while (picks.size() < target) {
                picks.add(rnd.nextInt(REELS * ROWS));
            }
            for (int idx : picks) {
                int r = idx / ROWS;
                int y = idx % ROWS;
                grid[r][y] = SCATTER;
            }
        }

        int[] multLadder = isFreeSpin ? new int[]{2,4,6,10} : new int[]{1,2,3,5};
        int multIdx = 0;
        int currentMult = multLadder[multIdx];

        long totalWin = 0;
        int scatterCount = countSymbol(grid, SCATTER);
        int maxScatter = scatterCount;

        List<Map<String, Object>> steps = new ArrayList<>();
        int cascade = 0;

        while (true) {
            cascade++;

            WinEval eval = evaluateWins(grid, totalBet, currentMult, PAY_DIVISOR);

            long scatterWin = 0;
            if (scatterCount >= 3) {
                long coefTenths = scatterCoefficient(scatterCount);
                long rawScatterWin = safeMul(safeMul(Math.max(1L, totalBet), coefTenths), Math.max(1, currentMult));
                scatterWin = rawScatterWin / PAY_DIVISOR;
                if (coefTenths > 0 && scatterWin <= 0) {
                    scatterWin = 1L;
                }
            }

            long stepWin = eval.win + scatterWin;
            totalWin += stepWin;

            Map<String, Object> step = new LinkedHashMap<>();
            step.put("cascade", cascade);
            step.put("multiplier", currentMult);
            step.put("grid", gridTo2D(grid));
            step.put("goldMask", goldMaskTo2D(gold));
            step.put("wins", eval.wins);
            step.put("scatterCount", scatterCount);
            step.put("scatterWin", scatterWin);
            step.put("stepWin", stepWin);
            steps.add(step);

            if (eval.win <= 0 && scatterWin <= 0) {
                break;
            }

            // Upgrade gold positions: any gold position that participated in any win becomes wild-lock
            for (int r = 0; r < REELS; r++) {
                for (int y = 0; y < ROWS; y++) {
                    if (eval.winningPositions[r][y] && gold[r][y] == 1) {
                        gold[r][y] = 2;
                    }
                }
            }

            // Explode winning symbols
            for (int r = 0; r < REELS; r++) {
                for (int y = 0; y < ROWS; y++) {
                    if (eval.winningPositions[r][y]) {
                        grid[r][y] = null;
                    }
                }
            }

            // Drop per reel
            for (int r = 0; r < REELS; r++) {
                List<String> col = new ArrayList<>();
                for (int y = ROWS - 1; y >= 0; y--) {
                    if (grid[r][y] != null) col.add(grid[r][y]);
                }
                for (int y = ROWS - 1; y >= 0; y--) {
                    String v;
                    int idx = ROWS - 1 - y;
                    if (idx < col.size()) {
                        v = col.get(idx);
                    } else {
                        v = randomSymbol();
                    }
                    if (gold[r][y] == 2 && !SCATTER.equals(v)) {
                        v = WILD;
                    }
                    grid[r][y] = v;
                }
            }

            scatterCount = countSymbol(grid, SCATTER);
            if (scatterCount > maxScatter) maxScatter = scatterCount;

            if (multIdx < multLadder.length - 1) {
                multIdx++;
                currentMult = multLadder[multIdx];
            }

            if (cascade >= 20) break;
        }

        // Free spins award:
        // - Base game: 10 + 2*(scatterCount-3)
        // - Free spins retrigger: 5 + 2*(scatterCount-3)
        int freeSpins = calcFreeSpinsAward(maxScatter, isFreeSpin);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("bet", totalBet);
        out.put("isFreeSpin", isFreeSpin);
        out.put("isPurchaseSpin", isPurchaseSpin);
        out.put("totalWin", totalWin);
        out.put("freeSpinsAwarded", freeSpins);
        out.put("finalGrid", gridTo2D(grid));
        out.put("finalGoldMask", goldMaskTo2D(gold));

        boolean jackpotHit = rnd.nextDouble() < 0.00025; // ~0.025% per spin

        return new SpinResult(totalWin, freeSpins, steps, out, jackpotHit);
    }

    private int calcFreeSpinsAward(int scatterCount, boolean isFreeSpin) {
        if (scatterCount < 3) return 0;
        int base = isFreeSpin ? 5 : 10;
        int extra = Math.max(0, scatterCount - 3) * 2;
        return base + extra;
    }


    private void fill(String[][] grid, int[][] gold) {
        for (int r = 0; r < REELS; r++) {
            for (int y = 0; y < ROWS; y++) {
                String s = randomSymbol();
                if (gold[r][y] == 2 && !SCATTER.equals(s)) s = WILD;
                grid[r][y] = s;
            }
        }
    }

    private String randomSymbol() {
        return symbolBag.get(rnd.nextInt(symbolBag.size()));
    }

    private int countSymbol(String[][] grid, String sym) {
        int c = 0;
        for (int r = 0; r < REELS; r++) {
            for (int y = 0; y < ROWS; y++) {
                if (sym.equals(grid[r][y])) c++;
            }
        }
        return c;
    }

    private record WinEval(long win, boolean[][] winningPositions, List<Map<String, Object>> wins) {}

    private WinEval evaluateWins(String[][] grid, long totalBet, int multiplier, long payDivisor) {
        boolean[][] winPos = new boolean[REELS][ROWS];
        List<Map<String, Object>> wins = new ArrayList<>();
        long total = 0;

        for (String sym : paytable.keySet()) {
            if (SCATTER.equals(sym)) continue;

            int[] counts = new int[REELS];
            int len = 0;
            for (int r = 0; r < REELS; r++) {
                int c = 0;
                for (int y = 0; y < ROWS; y++) {
                    String v = grid[r][y];
                    if (v == null) continue;
                    if (sym.equals(v) || WILD.equals(v)) c++;
                }
                if (c == 0) break;
                counts[r] = c;
                len++;
            }

            if (len < 3) continue;

            long ways = 1;
            for (int r = 0; r < len; r++) ways *= counts[r];

            List<List<Integer>> positions = new ArrayList<>();
            for (int r = 0; r < len; r++) {
                for (int y = 0; y < ROWS; y++) {
                    String v = grid[r][y];
                    if (v == null) continue;
                    if (sym.equals(v) || WILD.equals(v)) {
                        winPos[r][y] = true;
                        positions.add(List.of(r, y));
                    }
                }
            }

            int totalHits = positions.size();
            int basePay = paytable.get(sym)[Math.min(len, 5)];
            int coefTenths = basePay + Math.max(0, totalHits - 5) * 10;

            long rawWin = safeMul(safeMul(Math.max(1L, totalBet), coefTenths), Math.max(1, multiplier));
            long win = rawWin / payDivisor;
            if (coefTenths > 0 && win <= 0) {
                win = 1L;
            }

            total += win;

            Map<String, Object> w = new LinkedHashMap<>();
            w.put("symbol", sym);
            w.put("len", len);
            w.put("ways", ways);
            w.put("hitCount", totalHits);
            w.put("coefTenths", coefTenths);
            w.put("payout", win);
            w.put("positions", positions);
            wins.add(w);
        }

        return new WinEval(total, winPos, wins);
    }

    private long scatterCoefficient(int scatterCount) {
        if (scatterCount <= 0) return 0;
        int base = scatterPayOnTotalBet.getOrDefault(Math.min(5, scatterCount), 0);
        if (scatterCount > 5) {
            base += (scatterCount - 5) * 10;
        }
        return base;
    }

    private long safeMul(long a, long b) {
        if (a == 0 || b == 0) return 0L;
        if (a > Long.MAX_VALUE / b) return Long.MAX_VALUE;
        return a * b;
    }

    private List<List<String>> gridTo2D(String[][] grid) {
        List<List<String>> out = new ArrayList<>(REELS);
        for (int r = 0; r < REELS; r++) {
            List<String> col = new ArrayList<>(ROWS);
            for (int y = 0; y < ROWS; y++) {
                col.add(grid[r][y]);
            }
            out.add(col);
        }
        return out;
    }

    private List<List<Boolean>> goldMaskTo2D(int[][] gold) {
        List<List<Boolean>> out = new ArrayList<>(REELS);
        for (int r = 0; r < REELS; r++) {
            List<Boolean> col = new ArrayList<>(ROWS);
            for (int y = 0; y < ROWS; y++) {
                col.add(gold[r][y] > 0);
            }
            out.add(col);
        }
        return out;
    }
}
