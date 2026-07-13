package sopvn.demo.game.service;

import java.security.SecureRandom;
import java.util.*;

/**
 * Mahjong-ways-style cascading slots engine (simulation).
 *
 * Dynamic config support:
 * - ruleConfig controls mechanic limits: multiplier ladders, free spin awards, max cascades, jackpot chance.
 * - oddsProfile controls payout math: paytable, scatter pay, symbol weights, pay divisor.
 */
public class SlotsMahjongEngine {

    public static final int REELS = 5;
    public static final int ROWS = 5;
    public static final int WAYS = 3125;

    public static final String WILD = "WILD";
    public static final String SCATTER = "SCATTER";

    private final SecureRandom rnd = new SecureRandom();

    private static final Map<String, int[]> DEFAULT_PAYTABLE = Map.of(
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

    private static final Map<Integer, Integer> DEFAULT_SCATTER_PAY = Map.of(3, 4, 4, 10, 5, 20);
    private static final List<String> DEFAULT_SYMBOL_BAG = buildDefaultBag();

    private static List<String> buildDefaultBag() {
        List<String> bag = new ArrayList<>();
        addStatic(bag, "FA", 7);
        addStatic(bag, "ZH", 8);
        addStatic(bag, "WAN", 10);
        addStatic(bag, "BAM3", 11);
        addStatic(bag, "DOT2", 13);
        addStatic(bag, "FRAME", 10);
        addStatic(bag, "DOT5", 14);
        addStatic(bag, "DOT3", 16);
        addStatic(bag, "BAM1", 18);
        addStatic(bag, WILD, 3);
        addStatic(bag, SCATTER, 2);
        return Collections.unmodifiableList(bag);
    }

    private static void addStatic(List<String> bag, String s, int w) {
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
        return spin(totalBet, isFreeSpin, false, Map.of(), Map.of());
    }

    public SpinResult spin(long totalBet, boolean isFreeSpin, boolean isPurchaseSpin) {
        return spin(totalBet, isFreeSpin, isPurchaseSpin, Map.of(), Map.of());
    }

    public SpinResult spin(long totalBet, boolean isFreeSpin, boolean isPurchaseSpin,
                           Map<String, Object> ruleConfig,
                           Map<String, Object> oddsConfig) {
        if (totalBet <= 0) throw new IllegalArgumentException("Bet must be > 0");

        Map<String, Object> rule = ruleConfig == null ? Map.of() : ruleConfig;
        Map<String, Object> odds = oddsConfig == null ? Map.of() : oddsConfig;

        final long payDivisor = longValue(odds.get("payDivisor"), 10L);
        final Map<String, int[]> activePaytable = parsePaytable(mapValue(odds.get("paytable")), DEFAULT_PAYTABLE);
        final Map<Integer, Integer> activeScatterPay = parseScatterPay(mapValue(odds.get("scatterPay")), DEFAULT_SCATTER_PAY);
        final List<String> activeBag = parseSymbolWeights(mapValue(odds.get("symbolWeights")), DEFAULT_SYMBOL_BAG);
        final int[] baseLadder = parseIntArray(rule.get("baseMultiplierLadder"), new int[]{1, 2, 3, 5});
        final int[] freeLadder = parseIntArray(rule.get("freeMultiplierLadder"), new int[]{2, 4, 6, 10});
        final int maxCascades = intValue(rule.get("maxCascades"), 20);
        final double baseGoldChance = doubleValue(rule.get("baseGoldChance"), 0.08d);
        final double buyScatterBiasChance = doubleValue(rule.get("buyScatterBiasChance"), 0.55d);
        final double jackpotChance = doubleValue(odds.get("jackpotChance"), 0.00025d);

        int[][] gold = new int[REELS][ROWS];
        if (!isFreeSpin) {
            for (int r = 1; r <= 3; r++) {
                for (int y = 0; y < ROWS; y++) {
                    if (rnd.nextDouble() < baseGoldChance) gold[r][y] = 1;
                }
            }
        } else {
            for (int y = 0; y < ROWS; y++) gold[2][y] = 1;
        }

        String[][] grid = new String[REELS][ROWS];
        fill(grid, gold, activeBag);

        if (isPurchaseSpin) {
            int target = 3 + rnd.nextInt(3);
            Set<Integer> picks = new HashSet<>();
            while (picks.size() < target) picks.add(rnd.nextInt(REELS * ROWS));
            for (int idx : picks) {
                int r = idx / ROWS;
                int y = idx % ROWS;
                grid[r][y] = SCATTER;
            }

            // Bonus buy on the website is only an entry/teaser spin: it shows
            // exactly 3-5 Scatter symbols, awards the corresponding Free Spins,
            // then waits for the player to press Start. It must NOT cascade or
            // pay repeatedly, otherwise the client looks frozen while many
            // hidden cascade steps are being animated.
            int scatterCount = countSymbol(grid, SCATTER);
            int firstMultiplier = baseLadder.length == 0 ? 1 : baseLadder[0];

            Map<String, Object> step = new LinkedHashMap<>();
            step.put("cascade", 1);
            step.put("multiplier", firstMultiplier);
            step.put("grid", gridTo2D(grid));
            step.put("goldMask", goldMaskTo2D(gold));
            step.put("wins", Collections.emptyList());
            step.put("scatterCount", scatterCount);
            step.put("scatterWin", 0L);
            step.put("stepWin", 0L);

            int freeSpins = calcFreeSpinsAward(scatterCount, false, rule);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("bet", totalBet);
            out.put("isFreeSpin", false);
            out.put("isPurchaseSpin", true);
            out.put("totalWin", 0L);
            out.put("freeSpinsAwarded", freeSpins);
            out.put("scatterCount", scatterCount);
            out.put("finalGrid", gridTo2D(grid));
            out.put("finalGoldMask", goldMaskTo2D(gold));
            out.put("usedPayDivisor", payDivisor);

            return new SpinResult(0L, freeSpins, List.of(step), out, false);
        }

        int[] multLadder = isFreeSpin ? freeLadder : baseLadder;
        int multIdx = 0;
        int currentMult = multLadder.length == 0 ? 1 : multLadder[multIdx];

        long totalWin = 0;
        int scatterCount = countSymbol(grid, SCATTER);
        int maxScatter = scatterCount;

        List<Map<String, Object>> steps = new ArrayList<>();
        int cascade = 0;

        while (true) {
            cascade++;

            WinEval eval = evaluateWins(grid, totalBet, currentMult, payDivisor, activePaytable);

            // Scatter is a trigger/pay event for the current evaluated board only.
            // Important bug fix for web/mobile parity:
            // if 3+ Scatter appears while there is no normal ways win, we must NOT
            // keep cascading forever just because scatterWin > 0. The old logic
            // treated scatterWin as a cascade reason, so the same Scatter board kept
            // paying/animating until maxCascades and mobile looked frozen.
            long scatterWin = 0;
            if (scatterCount >= 3) {
                long coefTenths = scatterCoefficient(scatterCount, activeScatterPay);
                long rawScatterWin = safeMul(safeMul(Math.max(1L, totalBet), coefTenths), Math.max(1, currentMult));
                scatterWin = rawScatterWin / Math.max(1L, payDivisor);
                if (coefTenths > 0 && scatterWin <= 0) scatterWin = 1L;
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

            // Only normal ways wins cause symbols to explode and new symbols to drop.
            // Scatter alone awards/retriggers Free Spins but does not create another cascade.
            if (eval.win <= 0) break;

            for (int r = 0; r < REELS; r++) {
                for (int y = 0; y < ROWS; y++) {
                    if (eval.winningPositions[r][y] && gold[r][y] == 1) gold[r][y] = 2;
                }
            }

            for (int r = 0; r < REELS; r++) {
                for (int y = 0; y < ROWS; y++) {
                    if (eval.winningPositions[r][y]) grid[r][y] = null;
                }
            }

            for (int r = 0; r < REELS; r++) {
                List<String> col = new ArrayList<>();
                for (int y = ROWS - 1; y >= 0; y--) if (grid[r][y] != null) col.add(grid[r][y]);
                for (int y = ROWS - 1; y >= 0; y--) {
                    int idx = ROWS - 1 - y;
                    String v = idx < col.size() ? col.get(idx) : randomSymbol(activeBag);
                    if (gold[r][y] == 2 && !SCATTER.equals(v)) v = WILD;
                    grid[r][y] = v;
                }
            }

            scatterCount = countSymbol(grid, SCATTER);
            if (scatterCount > maxScatter) maxScatter = scatterCount;

            if (multIdx < multLadder.length - 1) {
                multIdx++;
                currentMult = multLadder[multIdx];
            }

            if (cascade >= maxCascades) break;
        }

        int freeSpins = calcFreeSpinsAward(maxScatter, isFreeSpin, rule);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("bet", totalBet);
        out.put("isFreeSpin", isFreeSpin);
        out.put("isPurchaseSpin", isPurchaseSpin);
        out.put("totalWin", totalWin);
        out.put("freeSpinsAwarded", freeSpins);
        out.put("finalGrid", gridTo2D(grid));
        out.put("finalGoldMask", goldMaskTo2D(gold));
        out.put("usedPayDivisor", payDivisor);

        boolean jackpotHit = rnd.nextDouble() < jackpotChance;
        return new SpinResult(totalWin, freeSpins, steps, out, jackpotHit);
    }

    private int calcFreeSpinsAward(int scatterCount, boolean isFreeSpin, Map<String, Object> rule) {
        if (scatterCount < 3) return 0;

        // Website rule used by the assignment: both the initial Scatter trigger
        // and a retrigger inside Free Spins use the same awards.
        // 3 Scatter = +10 spins, 4 Scatter = +12 spins, 5+ Scatter = +15 spins.
        int expected = scatterCount == 3 ? 10 : scatterCount == 4 ? 12 : 15;

        Map<String, Object> awards = mapValue(rule.get(isFreeSpin ? "freeSpinRetriggerAwards" : "freeSpinAwards"));
        int configured = intValue(awards.get(String.valueOf(Math.min(5, scatterCount))), -1);
        return configured >= 0 ? Math.max(configured, expected) : expected;
    }

    private void fill(String[][] grid, int[][] gold, List<String> bag) {
        for (int r = 0; r < REELS; r++) {
            for (int y = 0; y < ROWS; y++) {
                String s = randomSymbol(bag);
                if (gold[r][y] == 2 && !SCATTER.equals(s)) s = WILD;
                grid[r][y] = s;
            }
        }
    }

    private String randomSymbol(List<String> bag) {
        List<String> source = (bag == null || bag.isEmpty()) ? DEFAULT_SYMBOL_BAG : bag;
        return source.get(rnd.nextInt(source.size()));
    }

    private int countSymbol(String[][] grid, String sym) {
        int c = 0;
        for (int r = 0; r < REELS; r++) for (int y = 0; y < ROWS; y++) if (sym.equals(grid[r][y])) c++;
        return c;
    }

    private record WinEval(long win, boolean[][] winningPositions, List<Map<String, Object>> wins) {}

    private WinEval evaluateWins(String[][] grid, long totalBet, int multiplier, long payDivisor, Map<String, int[]> activePaytable) {
        boolean[][] winPos = new boolean[REELS][ROWS];
        List<Map<String, Object>> wins = new ArrayList<>();
        long total = 0;

        for (String sym : activePaytable.keySet()) {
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
            int[] pay = activePaytable.getOrDefault(sym, new int[]{0,0,0,0,0,0});
            int basePay = pay[Math.min(len, Math.min(5, pay.length - 1))];
            int extraPerHit = intValue(mapValue(Map.of()).get("extraPerHit"), 10);
            int coefTenths = basePay + Math.max(0, totalHits - 5) * extraPerHit;

            long rawWin = safeMul(safeMul(Math.max(1L, totalBet), coefTenths), Math.max(1, multiplier));
            long win = rawWin / Math.max(1L, payDivisor);
            if (coefTenths > 0 && win <= 0) win = 1L;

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

    private long scatterCoefficient(int scatterCount, Map<Integer, Integer> activeScatterPay) {
        if (scatterCount <= 0) return 0;
        int base = activeScatterPay.getOrDefault(Math.min(5, scatterCount), 0);
        if (scatterCount > 5) base += (scatterCount - 5) * 10;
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
            for (int y = 0; y < ROWS; y++) col.add(grid[r][y]);
            out.add(col);
        }
        return out;
    }

    private List<List<Boolean>> goldMaskTo2D(int[][] gold) {
        List<List<Boolean>> out = new ArrayList<>(REELS);
        for (int r = 0; r < REELS; r++) {
            List<Boolean> col = new ArrayList<>(ROWS);
            for (int y = 0; y < ROWS; y++) col.add(gold[r][y] > 0);
            out.add(col);
        }
        return out;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> mapValue(Object v) {
        if (v instanceof Map<?, ?> raw) {
            Map<String, Object> out = new LinkedHashMap<>();
            for (var e : raw.entrySet()) if (e.getKey() != null) out.put(String.valueOf(e.getKey()), e.getValue());
            return out;
        }
        return Map.of();
    }

    private static int intValue(Object v, int def) {
        if (v instanceof Number n) return n.intValue();
        if (v != null) try { return Integer.parseInt(String.valueOf(v).trim()); } catch (Exception ignored) {}
        return def;
    }

    private static long longValue(Object v, long def) {
        if (v instanceof Number n) return n.longValue();
        if (v != null) try { return Long.parseLong(String.valueOf(v).trim()); } catch (Exception ignored) {}
        return def;
    }

    private static double doubleValue(Object v, double def) {
        if (v instanceof Number n) return n.doubleValue();
        if (v != null) try { return Double.parseDouble(String.valueOf(v).trim()); } catch (Exception ignored) {}
        return def;
    }

    private static int[] parseIntArray(Object value, int[] def) {
        if (!(value instanceof Iterable<?> it)) return def;
        List<Integer> vals = new ArrayList<>();
        for (Object item : it) vals.add(intValue(item, 0));
        if (vals.isEmpty()) return def;
        int[] out = new int[vals.size()];
        for (int i = 0; i < vals.size(); i++) out[i] = vals.get(i);
        return out;
    }

    private static Map<String, int[]> parsePaytable(Map<String, Object> raw, Map<String, int[]> def) {
        if (raw.isEmpty()) return def;
        Map<String, int[]> out = new LinkedHashMap<>();
        for (var e : raw.entrySet()) {
            if (!(e.getValue() instanceof Iterable<?> it)) continue;
            List<Integer> vals = new ArrayList<>();
            for (Object item : it) vals.add(intValue(item, 0));
            if (vals.size() >= 6) {
                int[] arr = new int[vals.size()];
                for (int i = 0; i < vals.size(); i++) arr[i] = vals.get(i);
                out.put(e.getKey(), arr);
            }
        }
        return out.isEmpty() ? def : out;
    }

    private static Map<Integer, Integer> parseScatterPay(Map<String, Object> raw, Map<Integer, Integer> def) {
        if (raw.isEmpty()) return def;
        Map<Integer, Integer> out = new LinkedHashMap<>();
        for (var e : raw.entrySet()) out.put(intValue(e.getKey(), 0), intValue(e.getValue(), 0));
        out.remove(0);
        return out.isEmpty() ? def : out;
    }

    private static List<String> parseSymbolWeights(Map<String, Object> raw, List<String> def) {
        if (raw.isEmpty()) return def;
        List<String> out = new ArrayList<>();
        for (var e : raw.entrySet()) {
            int w = Math.max(0, intValue(e.getValue(), 0));
            for (int i = 0; i < w; i++) out.add(e.getKey());
        }
        return out.isEmpty() ? def : Collections.unmodifiableList(out);
    }
}
