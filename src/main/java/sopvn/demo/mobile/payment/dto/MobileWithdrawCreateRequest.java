package sopvn.demo.mobile.payment.dto;

import java.util.UUID;

public record MobileWithdrawCreateRequest(
        Long amountChip,
        String withdrawPassword,
        UUID otpRequestId,
        String otpCode,
        String otpChannel,
        String note
) {
}
