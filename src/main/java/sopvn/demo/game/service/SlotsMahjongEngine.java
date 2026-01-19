package sopvn.demo.game.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.util.*;

/**
 * A Mahjong-ways-style cascading slots engine (simulation).
 *
 * Features implemented to match the "Đường mạt chược" mechanical rules:
 * - 5 reels x 4 rows, 2000 ways (fixed)
 * - Wild substitutes for all symbols except Scatter
 * - Scatter triggers Free Spins
 * - Cascading (exploding wins + symbol drop + re-evaluate)
 * - Base multipliers: x1 -> x2 -> x3 -> x5 when consecutive wins occur
 * - Free spins: reel 3 becomes golden; multiplier ladder x2 -> x4 -> x6 -> x10
 * - Golden positions: if a winning symbol was on a golden position, next symbol landing there is converted to Wild
 */
public class SlotsMahjongEngine {

    public static final int REELS = 5;
    public static final int ROWS = 4;
    public static final int WAYS = 2000; // fixed for 5x4

    public static final String WILD = "WILD";
    public static final String SCATTER = "SCATTER";

    private final SecureRandom rnd = new SecureRandom();

    // Paytable values (unit: multiplier on bet-per-way). Derived from the screenshots user provided.
    // Only 3/4/5-of-a-kind pay for ways.
    private final Map<String, int[]> paytable = Map.of(
            "FA",   new int[]{0,0,0,10,25,50},  // 发 (green)
            "ZH",   new int[]{0,0,0,8,20,40},   // 中 (red)
            "WAN",  new int[]{0,0,0,5,10,15},   // 万
            "BAM3", new int[]{0,0,0,3,5,12},    // bamboo triple
            "DOT2", new int[]{0,0,0,1,3,6},     // dot 2
            "FRAME",new int[]{0,0,0,6,15,30},   // blue frame
            "DOT5", new int[]{0,0,0,3,5,12},    // dots 5
            "DOT3", new int[]{0,0,0,2,4,10},    // dots 3
            "BAM1", new int[]{0,0,0,1,3,6},     // bamboo 1
            WILD,    new int[]{0,0,0,20,50,100}  // wild also pays
    );

    // Scatter pays on total bet (not ways). Conservative values for simulation.
    private final Map<Integer, Integer> scatterPayOnTotalBet = Map.of(
            3, 2,
            4, 10,
            5, 50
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
        if (totalBet <= 0) throw new IllegalArgumentException("Bet must be > 0");

        long betPerWay = BigDecimal.valueOf(totalBet)
                .divide(BigDecimal.valueOf(WAYS), 6, RoundingMode.DOWN)
                .multiply(BigDecimal.valueOf(1_000_000L))
                .longValue();
        // We store bet-per-way scaled (micro) to avoid floating. We'll convert later.

        // Golden overlay state: 0 none, 1 gold, 2 wild-lock (if a gold position won previously)
        int[][] gold = new int[REELS][ROWS];

        // Base: some random gold on reels 2..4 (index 1..3)
        if (!isFreeSpin) {
            for (int r = 1; r <= 3; r++) {
                for (int y = 0; y < ROWS; y++) {
                    if (rnd.nextDouble() < 0.08) gold[r][y] = 1;
                }
            }
        } else {
            // Free spins: reel 3 (index 2) is all gold, except that incoming wild/scatter should stay.
            for (int y = 0; y < ROWS; y++) gold[2][y] = 1;
        }

        // Initial grid
        String[][] grid = new String[REELS][ROWS];
        fill(grid, gold);

        int[] multLadder = isFreeSpin ? new int[]{2,4,6,10} : new int[]{1,2,3,5};
        int multIdx = 0;
        int currentMult = multLadder[multIdx];

        long totalWin = 0;
        int scatterCount = countSymbol(grid, SCATTER);
        int freeSpins = 0;
        if (!isFreeSpin && scatterCount >= 3) {
            freeSpins = 10 + Math.max(0, scatterCount - 3) * 2;
        }

        List<Map<String, Object>> steps = new ArrayList<>();
        int cascade = 0;

        while (true) {
            cascade++;

            // Compute ways wins
            WinEval eval = evaluateWins(grid, betPerWay, currentMult);

            long scatterWin = 0;
            if (scatterCount >= 3) {
                int m = scatterPayOnTotalBet.getOrDefault(scatterCount, 0);
                scatterWin = totalBet * m;
            }

            long stepWin = eval.win + scatterWin;
            totalWin += stepWin;

            Map<String, Object> step = new LinkedHashMap<>();
            step.put("cascade", cascade);
            step.put("multiplier", currentMult);
            step.put("grid", gridToList(grid, gold));
            step.put("waysWins", eval.wins);
            step.put("scatterCount", scatterCount);
            step.put("scatterWin", scatterWin);
            step.put("stepWin", stepWin);
            steps.add(step);

            if (eval.win <= 0) {
                // no ways win -> stop cascades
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
                // refill
                for (int y = ROWS - 1; y >= 0; y--) {
                    String v;
                    int idx = ROWS - 1 - y;
                    if (idx < col.size()) {
                        v = col.get(idx);
                    } else {
                        v = randomSymbol();
                    }
                    // Apply wild-lock overlay
                    if (gold[r][y] == 2 && !SCATTER.equals(v)) {
                        v = WILD;
                    }
                    // Free spins: reel 3 gold already applied in gold[][]
                    grid[r][y] = v;
                }
            }

            // Update scatter count for next cascade (typically scatters do not explode in many games; we keep them in grid)
            scatterCount = countSymbol(grid, SCATTER);

            // Increase multiplier ladder if there was any win
            if (multIdx < multLadder.length - 1) {
                multIdx++;
                currentMult = multLadder[multIdx];
            }

            // Safety brake to avoid infinite loops
            if (cascade >= 20) break;
        }

        // Build minimal outcome JSON for audit/logging
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("bet", totalBet);
        out.put("isFreeSpin", isFreeSpin);
        out.put("totalWin", totalWin);
        out.put("freeSpinsAwarded", freeSpins);
        out.put("finalGrid", gridToList(grid, gold));

        // Jackpot (simulation): very rare, independent hit. If you prefer a deterministic trigger,
        // move this rule into DB and make it depend on a special symbol.
        boolean jackpotHit = rnd.nextDouble() < 0.00025; // ~0.025% per spin

        return new SpinResult(totalWin, freeSpins, steps, out, jackpotHit);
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
        for (int r = 0; r < REELS; r++) for (int y = 0; y < ROWS; y++) if (sym.equals(grid[r][y])) c++;
        return c;
    }

    private record WinEval(long win, boolean[][] winningPositions, List<Map<String, Object>> wins) {}

    private WinEval evaluateWins(String[][] grid, long betPerWayMicro, int multiplier) {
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

            int basePay = paytable.get(sym)[len];
            // payout = ways * basePay * betPerWay * multiplier
            // betPerWay stored in micro; convert back by /1_000_000 at the end.
            long winMicro = ways * (long) basePay * betPerWayMicro * (long) multiplier;
            long win = winMicro / 1_000_000L;
            if (win <= 0) continue;

            total += win;

            // mark positions that are sym or wild within winning reels
            for (int r = 0; r < len; r++) {
                for (int y = 0; y < ROWS; y++) {
                    String v = grid[r][y];
                    if (v == null) continue;
                    if (sym.equals(v) || WILD.equals(v)) winPos[r][y] = true;
                }
            }

            Map<String, Object> w = new LinkedHashMap<>();
            w.put("symbol", sym);
            w.put("len", len);
            w.put("ways", ways);
            w.put("base", basePay);
            w.put("payout", win);
            wins.add(w);
        }

        return new WinEval(total, winPos, wins);
    }

    private List<Map<String, Object>> gridToList(String[][] grid, int[][] gold) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (int r = 0; r < REELS; r++) {
            for (int y = 0; y < ROWS; y++) {
                Map<String, Object> cell = new LinkedHashMap<>();
                cell.put("reel", r);
                cell.put("row", y);
                cell.put("sym", grid[r][y]);
                cell.put("gold", gold[r][y]);
                out.add(cell);
            }
        }
        return out;
    }
}
