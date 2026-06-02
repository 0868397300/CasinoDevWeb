package sopvn.demo.gamedt.dto.plinko;

import java.util.List;
import java.util.Map;

public record PlinkoStateResponse(
        long chipBalance,
        int selectedRows,
        String selectedRisk,
        List<Double> bucketMultipliers,
        List<Integer> pathSteps,
        int landedBucket,
        double landedMultiplier,
        long lastStake,
        long lastPayout,
        long lastNet,
        List<PlinkoRoundHistoryItem> recentRounds,
        Map<String, Object> ruleConfig
) {
}