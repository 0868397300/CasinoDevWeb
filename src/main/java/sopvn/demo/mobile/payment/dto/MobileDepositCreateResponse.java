package sopvn.demo.mobile.payment.dto;

import java.math.BigDecimal;

public record MobileDepositCreateResponse(
        String paymentUrl,
        Long packageId,
        String packageCode,
        String packageName,
        BigDecimal priceAmount,
        long chipAmount,
        long bonusChip,
        long totalChip,
        String bankCode,
        String gateway,
        String status,
        String message
) {
}
