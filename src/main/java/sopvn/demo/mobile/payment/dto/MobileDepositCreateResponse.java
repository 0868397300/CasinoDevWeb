package sopvn.demo.mobile.payment.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record MobileDepositCreateResponse(
        String paymentUrl,
        Long orderId,
        String orderCode,
        Long packageId,
        String packageCode,
        String packageName,
        BigDecimal priceAmount,
        long chipAmount,
        long packageBonusChip,
        long paymentBonusChip,
        long promotionBonusChip,
        long bonusChip,
        long totalChip,
        String bankCode,
        String gateway,
        Long promotionId,
        String promotionName,
        String status,
        String statusLabel,
        String statusMessage,
        boolean duplicate,
        LocalDateTime createdAt,
        LocalDateTime expiresAt,
        String message
) {
}
