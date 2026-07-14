package sopvn.demo.payment.viewmodel;

import java.time.LocalDateTime;
import java.util.List;
import sopvn.demo.payment.service.WagerRequirementService;

public class WithdrawCenterVm {
    public boolean bankLinked;
    public boolean bankAccountNameLocked;
    public String bankAccountName;
    public String bankCode;
    public String bankName;
    public String bankAccountNo;
    public LocalDateTime bankLinkedAt;

    public boolean withdrawPasswordSet;
    public Integer withdrawFailedAttempts;
    public LocalDateTime withdrawLockedUntil;

    public long availableBalance;
    public long heldBalance;
    public long pendingWithdrawCount;

    public String vipCode;
    public int vipLevel;
    public int dailyWithdrawLimit;
    public long todayWithdrawCount;
    public long remainingWithdrawCount;
    public boolean dailyWithdrawLimitReached;

    public long minWithdrawAmount;
    public long maxWithdrawAmount;
    public long effectiveMaxWithdrawAmount;

    public long depositRequiredWager;
    public long depositCurrentWager;
    public long depositRemainingWager;

    public long promotionRequiredWager;
    public long promotionCurrentWager;
    public long promotionRemainingWager;

    public long cashbackRequiredWager;
    public long cashbackCurrentWager;
    public long cashbackRemainingWager;
    public List<WagerRequirementService.GameWagerDetail> cashbackWagerDetails = List.of();

    public long totalRequiredWager;
    public long totalCurrentWager;
    public long remainingWager;
    public boolean wageringCompleted;
    public boolean wagerHistoryAvailable;
    public String wagerBlockedMessage;

}
