package sopvn.demo.payment.viewmodel;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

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

    public long totalRequiredWager;
    public long totalCurrentWager;
    public long remainingWager;
    public boolean wageringCompleted;

    public List<WithdrawRequestRowVm> recentRequests = new ArrayList<>();
}
