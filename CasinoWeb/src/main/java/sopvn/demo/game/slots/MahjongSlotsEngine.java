package sopvn.demo.game.slots;

import java.security.SecureRandom;
import java.util.*;

/**
 * Engine mô phỏng "Nổ hũ - Đường mạt chược": 5 reels x 3 rows, trả thưởng theo paylines.
 * Mục tiêu: đủ để demo cược/settle/wallet/jackpot. Có thể thay bằng ruleset từ DB sau.
 */
public class MahjongSlotsEngine {

    public static final int REELS = 5;
    public static final int ROWS = 3;

    public record SpinOutcome(
            String[][] grid,
            long winAmount,
            List<WinningLine> winningLines,
            boolean jackpotTriggered
    ) {}

    public record WinningLine(int lineIndex, String symbol, int count, long payout) {}

    private final SecureRandom rng = new SecureRandom();

    // Symbol weights (tùy chỉnh để game "giống" slot): jackpot rất hiếm
    private static final LinkedHashMap<String, Integer> WEIGHTS = new LinkedHashMap<>();
    static {
        WEIGHTS.put("BAMBOO", 22);
        WEIGHTS.put("COIN", 20);
        WEIGHTS.put("CHAR", 18);
        WEIGHTS.put("DOT", 18);
        WEIGHTS.put("DRAGON", 10);
        WEIGHTS.put("WILD", 5);
        WEIGHTS.put("JACKPOT", 1);
    }

    // Paytable: multiplier theo (symbol,count). LineBet * multiplier = payout.
    private static final Map<String, Map<Integer, Integer>> PAYTABLE = new HashMap<>();
    static {
        PAYTABLE.put("BAMBOO", Map.of(3, 3, 4, 10, 5, 50));
        PAYTABLE.put("COIN", Map.of(3, 3, 4, 12, 5, 60));
        PAYTABLE.put("CHAR", Map.of(3, 4, 4, 15, 5, 80));
        PAYTABLE.put("DOT", Map.of(3, 4, 4, 18, 5, 90));
        PAYTABLE.put("DRAGON", Map.of(3, 8, 4, 30, 5, 150));
        PAYTABLE.put("WILD", Map.of(3, 10, 4, 50, 5, 250));
        // JACKPOT payout = lấy pool, không dùng paytable
    }

    // 9 paylines cơ bản (index row 0..2)
    private static final int[][] LINES = new int[][]{
            {1,1,1,1,1}, // middle
            {0,0,0,0,0}, // top
            {2,2,2,2,2}, // bottom
            {0,1,2,1,0},
            {2,1,0,1,2},
            {0,0,1,0,0},
            {2,2,1,2,2},
            {1,0,0,0,1},
            {1,2,2,2,1}
    };

    public int getDefaultLineCount() {
        return LINES.length;
    }

    public SpinOutcome spin(long totalBet, Integer requestedLines) {
        int lineCount = requestedLines == null ? getDefaultLineCount() : Math.max(1, Math.min(requestedLines, LINES.length));
        long lineBet = Math.max(1L, totalBet / lineCount);

        String[][] grid = new String[ROWS][REELS];
        for (int c = 0; c < REELS; c++) {
            for (int r = 0; r < ROWS; r++) {
                grid[r][c] = pickSymbol();
            }
        }

        // Jackpot trigger: middle row all JACKPOT
        boolean jackpotTriggered = true;
        for (int c = 0; c < REELS; c++) {
            if (!"JACKPOT".equals(grid[1][c])) {
                jackpotTriggered = false;
                break;
            }
        }

        long win = 0L;
        List<WinningLine> wins = new ArrayList<>();

        for (int i = 0; i < lineCount; i++) {
            int[] line = LINES[i];
            // Determine base symbol from left to right (WILD substitutes)
            String base = null;
            int count = 0;
            for (int c = 0; c < REELS; c++) {
                String s = grid[line[c]][c];
                if (base == null) {
                    if ("WILD".equals(s)) {
                        // chưa chọn base, tạm thời vẫn tính nhưng chưa set base
                        count++;
                        continue;
                    }
                    if ("JACKPOT".equals(s)) {
                        // jackpot symbol không tính payline payout (để dành pool)
                        break;
                    }
                    base = s;
                    count++;
                } else {
                    if (s.equals(base) || "WILD".equals(s)) {
                        count++;
                    } else {
                        break;
                    }
                }
            }

            // Nếu base vẫn null => toàn WILD ở đầu line. Khi đó coi như base=WILD.
            if (base == null && count > 0) base = "WILD";

            if (base != null && count >= 3) {
                int mult = PAYTABLE.getOrDefault(base, Map.of()).getOrDefault(count, 0);
                if (mult > 0) {
                    long payout = lineBet * mult;
                    win += payout;
                    wins.add(new WinningLine(i, base, count, payout));
                }
            }
        }

        return new SpinOutcome(grid, win, wins, jackpotTriggered);
    }

    private String pickSymbol() {
        int total = 0;
        for (int w : WEIGHTS.values()) total += w;
        int x = rng.nextInt(total);
        int acc = 0;
        for (var e : WEIGHTS.entrySet()) {
            acc += e.getValue();
            if (x < acc) return e.getKey();
        }
        return "BAMBOO";
    }
}
