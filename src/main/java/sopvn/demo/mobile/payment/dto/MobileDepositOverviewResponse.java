package sopvn.demo.mobile.payment.dto;

import java.math.BigDecimal;
import java.util.List;

public record MobileDepositOverviewResponse(
        List<MobileDepositPackageResponse> packages,
        List<MobileDepositPromotionResponse> promotions,
        List<MobileDepositOrderResponse> recentOrders,
        boolean bankLinked,
        long exchangeRateVndPerChip,
        BigDecimal minAmount,
        BigDecimal maxAmount,
        int paymentWindowMinutes,
        String gateway,
        String mode
) {
}
