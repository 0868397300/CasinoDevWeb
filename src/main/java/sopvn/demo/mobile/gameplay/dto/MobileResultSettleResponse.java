package sopvn.demo.mobile.gameplay.dto;

public record MobileResultSettleResponse(
        Long resultId,
        Long betId,
        Long roundId,
        Long userId,
        Long stakeAmount,
        Long payoutAmount,
        Long walletDelta,
        String outcome,
        String betStatus,
        String roundStatus,
        String resultJson,
        String resultHash,
        String settledAt,
        WalletSnapshot wallet,
        LedgerSnapshot ledger,
        boolean duplicateResult
) {
    public record WalletSnapshot(
            Long walletId,
            String currencyCode,
            Long availableBalance,
            Long heldBalance,
            Long balanceBefore,
            Long balanceAfter
    ) {}

    public record LedgerSnapshot(
            Long ledgerId,
            String type,
            String direction,
            Long amount,
            String refType,
            Long refId
    ) {}
}