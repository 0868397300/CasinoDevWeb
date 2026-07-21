package sopvn.demo.mobile.payment.dto;

import java.util.List;

public record MobileDepositHistoryResponse(
        List<MobileDepositOrderResponse> orders,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean hasNext,
        String status
) {
}
