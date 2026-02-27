package sopvn.demo.client.viewmodel;

import java.time.LocalDateTime;

public class MyCenterVm {
    public String username;
    public String vipName;
    public Long vipPoints;
    public Long chipBalance;

    // SQL Server thường map DATETIME/DATETIME2 -> LocalDateTime (không có offset)
    public LocalDateTime createdAt;
    public LocalDateTime lastLoginAt;
    public String lastLoginIp;

    public long pendingDepositCount;
    public long pendingWithdrawCount;

    public MyCenterVm() {}
}