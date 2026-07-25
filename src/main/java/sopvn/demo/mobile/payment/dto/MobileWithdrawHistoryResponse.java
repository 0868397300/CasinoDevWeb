package sopvn.demo.mobile.payment.dto;

import java.util.List;

public record MobileWithdrawHistoryResponse(
        List<MobileWithdrawRequestResponse> requests,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean hasNext,
        String status
) {
}
