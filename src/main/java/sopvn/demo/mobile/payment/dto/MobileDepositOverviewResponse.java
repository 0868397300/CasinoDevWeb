package sopvn.demo.mobile.payment.dto;

import java.math.BigDecimal;
import java.util.List;

public record MobileDepositOverviewResponse(
        List<MobileDepositPackageResponse> packages,
        boolean bankLinked,
        long exchangeRateVndPerChip,
        BigDecimal minAmount,
        BigDecimal maxAmount,
        String gateway,
        String mode
) {
}
