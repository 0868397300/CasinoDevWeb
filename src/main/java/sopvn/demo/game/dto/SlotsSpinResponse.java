package sopvn.demo.game.dto;

import java.util.List;
import java.util.Map;

public record SlotsSpinResponse(
        String gameCode,
        long bet,
        long win,
        long balance,
        long jackpotPool,
        boolean jackpotHit,
        long jackpotWin,
        int freeSpinsAwarded,
        int freeSpinsRemaining,
        List<Map<String, Object>> steps,
        Map<String, Object> ruleConfig
) {}
