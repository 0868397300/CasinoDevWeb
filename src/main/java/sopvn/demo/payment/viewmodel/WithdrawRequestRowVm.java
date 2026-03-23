package sopvn.demo.payment.viewmodel;

import java.time.LocalDateTime;

public class WithdrawRequestRowVm {
    public Long id;
    public Long amountChip;
    public String status;
    public String bankName;
    public String bankAccountNo;
    public String bankAccountName;
    public String note;
    public LocalDateTime createdAt;
}
