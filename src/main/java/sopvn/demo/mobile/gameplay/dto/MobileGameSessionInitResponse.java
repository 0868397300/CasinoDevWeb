package sopvn.demo.mobile.gameplay.dto;

import java.util.List;
import java.util.Map;

public record MobileGameSessionInitResponse(
        SessionInfo session,
        GameInfo game,
        RoomInfo room,
        WalletInfo wallet,
        BetLimitInfo betLimits,
        Map<String, Object> rules,
        Map<String, Object> odds,
        List<RecentResultInfo> recentResults
) {
    public record SessionInfo(
            Long id,
            String mode,
            String status,
            String startedAt,
            boolean restored
    ) {}

    public record GameInfo(
            Long id,
            String code,
            String name,
            String status,
            Long minBet,
            Long maxBet,
            boolean hasDemo
    ) {}

    public record RoomInfo(
            Long id,
            String code,
            String name,
            String status,
            Long minBet,
            Long maxBet,
            Integer maxPlayers,
            Integer currentPlayers
    ) {}

    public record WalletInfo(
            Long id,
            String currencyCode,
            Long availableBalance,
            Long heldBalance,
            boolean canBet
    ) {}

    public record BetLimitInfo(
            Long minBet,
            Long maxBet
    ) {}

    public record RecentResultInfo(
            Long roundId,
            String resultJson,
            String resultHash,
            String createdAt
    ) {}
}