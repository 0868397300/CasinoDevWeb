package sopvn.demo.gamedt.dto.plinko;

public record PlinkoRoundHistoryItem(
        long roundRef,
        int rows,
        String risk,
        int bucketIndex,
        double multiplier,
        long stake,
        long payout,
        long net,
        String finishedAt
) {
}