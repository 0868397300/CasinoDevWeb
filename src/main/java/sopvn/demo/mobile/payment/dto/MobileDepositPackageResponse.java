package sopvn.demo.mobile.payment.dto;

import java.math.BigDecimal;

public record MobileDepositPackageResponse(
        Long id,
        String code,
        String name,
        BigDecimal priceAmount,
        long chipAmount,
        long bonusChip,
        long paymentBonusChip,
        long totalChip,
        BigDecimal bonusPercent,
        boolean active
) {
}
