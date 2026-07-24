package sopvn.demo.mobile.payment.dto;

public record MobileWithdrawCreateResponse(
        boolean success,
        String message,
        Long requestId,
        MobileWithdrawRequestResponse request
) {
}
