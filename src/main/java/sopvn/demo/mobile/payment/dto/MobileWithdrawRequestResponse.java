package sopvn.demo.mobile.payment.dto;

import java.time.LocalDateTime;

public record MobileWithdrawRequestResponse(
        Long id,
        Long amountChip,
        String status,
        String statusLabel,
        String statusMessage,
        String note,
        String bankCode,
        String bankName,
        String maskedBankAccountNo,
        String bankAccountName,
        LocalDateTime createdAt,
        LocalDateTime decidedAt,
        boolean active
) {
}
