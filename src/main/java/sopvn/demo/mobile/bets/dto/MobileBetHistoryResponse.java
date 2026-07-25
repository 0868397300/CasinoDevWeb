package sopvn.demo.mobile.bets.dto;

import java.util.List;

public record MobileBetHistoryResponse(
        List<MobileBetRowResponse> entries,
        List<MobileBetProviderResponse> providers,
        List<MobileBetGameResponse> games,
        long totalStake,
        long totalPayout,
        long totalProfit,
        int totalElements
) {}
