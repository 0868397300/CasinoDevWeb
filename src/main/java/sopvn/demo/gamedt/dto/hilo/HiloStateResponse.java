package sopvn.demo.gamedt.dto.hilo;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public record HiloStateResponse(
        String status,
        long stake,
        BigDecimal currentMultiplier,
        BigDecimal potentialWin,
        long chipBalance,

        HiloCardView currentCard,
        HiloCardView revealedCard,

        String lastOption,
        String lastOutcome,

        BigDecimal highOdds,
        BigDecimal sameOdds,
        BigDecimal lowOdds,

        boolean canStart,
        boolean canPick,
        boolean canCashout,
        boolean canSkip,

        boolean canPickHigh,
        boolean canPickSame,
        boolean canPickLow,

        int skipRemaining,
        boolean previewMode,
        List<HiloCardView> history,
        List<HiloRoundHistoryItem> recentRounds,
        Map<String, Object> ruleConfig
) {
}