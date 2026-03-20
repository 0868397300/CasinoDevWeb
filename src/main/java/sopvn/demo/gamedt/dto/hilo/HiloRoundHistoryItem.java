package sopvn.demo.gamedt.dto.hilo;

public record HiloRoundHistoryItem(
        long roundRef,
        long stake,
        long payout,
        long net,
        String result,
        String finishedAt,
        String startCard,
        String endCard
) {
}