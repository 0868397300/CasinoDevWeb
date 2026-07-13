package sopvn.demo.payment.viewmodel;

import java.time.LocalDateTime;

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

    public long minWithdrawAmount;
    public long maxWithdrawAmount;
    public long effectiveMaxWithdrawAmount;

    public long totalRequiredWager;
    public long totalCurrentWager;
    public long remainingWager;
    public boolean wageringCompleted;

}
