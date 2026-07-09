package sopvn.demo.mobile.gameplay.dto;

import java.math.BigDecimal;

public record MobileResultSettleRequest(
        Long betId,
        String forceOutcome,
        BigDecimal multiplier
) {
    public String normalizedOutcome() {
        if (forceOutcome == null || forceOutcome.isBlank()) {
            return null;
        }

        String value = forceOutcome.trim().toUpperCase();

        if ("WIN".equals(value) || "WON".equals(value)) {
            return "WIN";
        }

        if ("LOSE".equals(value) || "LOSS".equals(value) || "LOST".equals(value)) {
            return "LOSE";
        }

        return null;
    }

    public BigDecimal normalizedMultiplier() {
        if (multiplier == null || multiplier.compareTo(BigDecimal.ZERO) <= 0) {
            return new BigDecimal("2.0");
        }

        return multiplier;
    }
}