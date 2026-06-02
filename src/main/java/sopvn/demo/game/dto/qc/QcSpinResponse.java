package sopvn.demo.game.dto.qc;

import java.util.List;
import java.util.Map;

public record QcSpinResponse(
        String gameCode,
        long betUsed,
        boolean inFreeSpins,
        int freeSpinsRemaining,
        long lockedBet,
        int multiplier,               // current multiplier (carry in FS)
        long totalWinThisSpin,
        long balanceAfter,
        int rows,
        int cols,
        int[] colHeights,             // [6,5,6,5,4]
        String[][] grid,              // rows x cols, top-to-bottom
        List<Map<String,Object>> cascades, // each cascade {win, multiplier, wins:[...], removed:[[r,c]...]}
        long jackpotPool,
        boolean jackpotHit,
        long jackpotWin,
        Map<String, Object> ruleConfig
) {}