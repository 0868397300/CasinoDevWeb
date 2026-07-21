package sopvn.demo.mobile.payment.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record MobileDepositOrderResponse(
        Long id,
        String orderCode,
        BigDecimal amount,
        String status,
        String statusLabel,
        String statusMessage,
        String gateway,
        String bankCode,
        Long packageId,
        String packageName,
        Long promotionId,
        String promotionName,
        LocalDateTime createdAt,
        LocalDateTime completedAt,
        LocalDateTime expiresAt,
        long remainingSeconds,
        boolean active
) {
}
