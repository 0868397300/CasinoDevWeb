package sopvn.demo.mobile.payment.dto;

public record MobileWithdrawCreateRequest(
        Long amountChip,
        String withdrawPassword,
        String otpRequestId,
        String otpCode,
        String otpChannel,
        String note
) {
}
