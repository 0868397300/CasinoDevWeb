package sopvn.demo.mobile.account.dto;

import java.time.LocalDateTime;
import java.util.List;

public record MobileBankOverviewResponse(
        boolean linked,
        boolean accountNameLocked,
        String bankCode,
        String bankName,
        String bankAccountNo,
        String maskedBankAccountNo,
        String bankAccountName,
        LocalDateTime bankLinkedAt,
        long pendingDepositCount,
        long pendingWithdrawCount,
        LocalDateTime lastDepositAt,
        LocalDateTime lastWithdrawAt,
        List<MobileBankOptionResponse> bankOptions
) {
}
