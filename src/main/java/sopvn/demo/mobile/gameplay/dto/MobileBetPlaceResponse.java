package sopvn.demo.mobile.gameplay.dto;

public record MobileBetPlaceResponse(
        Long betId,
        Long roundId,
        Long sessionId,
        Long gameId,
        Long roomId,
        Long userId,
        Long amount,
        String status,
        String clientRequestId,
        String placedAt,
        WalletSnapshot wallet,
        boolean duplicateRequest
) {
    public record WalletSnapshot(
            Long walletId,
            String currencyCode,
            Long availableBalance,
            Long heldBalance
    ) {}
}