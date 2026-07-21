package sopvn.demo.mobile.payment.dto;

import java.math.BigDecimal;

public record MobileDepositCreateRequest(
        Long packageId,
        BigDecimal amount,
        String bankCode,
        Long promotionId
) {
}
