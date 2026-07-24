package sopvn.demo.mobile.payment.dto;

import java.time.LocalDateTime;
import java.util.List;

public record MobileWithdrawOverviewResponse(
        boolean bankLinked,
        boolean bankAccountNameLocked,
        String bankAccountName,
        String bankCode,
        String bankName,
        String maskedBankAccountNo,
        LocalDateTime bankLinkedAt,
        boolean withdrawPasswordSet,
        int withdrawFailedAttempts,
        LocalDateTime withdrawLockedUntil,
        long availableBalance,
        long heldBalance,
        long pendingWithdrawCount,
        String vipCode,
        int vipLevel,
        int dailyWithdrawLimit,
        long todayWithdrawCount,
        long remainingWithdrawCount,
        boolean dailyWithdrawLimitReached,
        long minWithdrawAmount,
        long maxWithdrawAmount,
        long effectiveMaxWithdrawAmount,
        long depositRequiredWager,
        long depositCurrentWager,
        long depositRemainingWager,
        long promotionRequiredWager,
        long promotionCurrentWager,
        long promotionRemainingWager,
        long totalRequiredWager,
        long totalCurrentWager,
        long remainingWager,
        boolean wageringCompleted,
        List<MobileWithdrawRequestResponse> recentRequests
) {
}
