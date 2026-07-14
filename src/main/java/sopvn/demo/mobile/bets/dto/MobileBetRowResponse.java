package sopvn.demo.mobile.bets.dto;

import java.time.LocalDateTime;

public record MobileBetRowResponse(
        long betId,
        long roundNo,
        String status,
        String statusLabel,
        LocalDateTime placedAt,
        long totalStake,
        long payout,
        long profit,
        long validStake,
        long gameId,
        String gameName,
        String gameCode,
        long providerId,
        String providerName
) {}
