package sopvn.demo.mobile.gameplay.dto;

import java.math.BigDecimal;

public record MobileBetPlaceRequest(
        Long sessionId,
        Long amount,
        Long roomId,
        String clientRequestId,
        String betTypeCode,
        String selectionCode,
        BigDecimal odds
) {
    public String normalizedClientRequestId() {
        return clientRequestId == null ? null : clientRequestId.trim();
    }

    public String normalizedBetTypeCode() {
        String value = betTypeCode == null ? "BASE_BET" : betTypeCode.trim().toUpperCase();
        return value.isBlank() ? "BASE_BET" : value;
    }

    public String normalizedSelectionCode() {
        String value = selectionCode == null ? "PLAY" : selectionCode.trim().toUpperCase();
        return value.isBlank() ? "PLAY" : value;
    }

    public BigDecimal normalizedOdds() {
        if (odds == null || odds.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ONE;
        }
        return odds;
    }
}