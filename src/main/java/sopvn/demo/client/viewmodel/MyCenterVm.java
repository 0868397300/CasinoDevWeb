package sopvn.demo.client.viewmodel;

import java.time.LocalDateTime;

public class MyCenterVm {
    public String username;
    public String vipName;
    public Long vipPoints;
    /**
     * chipBalance được giữ để tương thích template cũ.
     * Giá trị này bằng availableBalance, không bao gồm tiền đang giữ.
     */
    public Long chipBalance;
    public Long availableBalance;
    public Long heldBalance;
    public Long totalBalance;

    // SQL Server thường map DATETIME/DATETIME2 -> LocalDateTime (không có offset)
    public LocalDateTime createdAt;
    public LocalDateTime lastLoginAt;
    public String lastLoginIp;

    public long pendingDepositCount;
    public long pendingWithdrawCount;

    public MyCenterVm() {}
}