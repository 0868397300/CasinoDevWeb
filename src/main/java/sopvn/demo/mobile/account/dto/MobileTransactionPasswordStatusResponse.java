package sopvn.demo.mobile.account.dto;

import java.time.LocalDateTime;

public record MobileTransactionPasswordStatusResponse(
        boolean passwordSet,
        LocalDateTime changedAt,
        int failedAttempts,
        LocalDateTime lockedUntil,
        String usageMessage
) {
}
