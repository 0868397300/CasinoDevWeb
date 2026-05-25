package sopvn.demo.client.viewmodel;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class BankAccountVm {
    private boolean linked;
    private boolean accountNameLocked;

    private String bankCode;
    private String bankName;
    private String bankAccountNo;
    private String bankAccountName;
    private LocalDateTime bankLinkedAt;

    private long pendingDepositCount;
    private long pendingWithdrawCount;
    private LocalDateTime lastDepositAt;
    private LocalDateTime lastWithdrawAt;

    private List<BankOptionVm> bankOptions = new ArrayList<>();

    public boolean isLinked() {
        return linked;
    }

    public void setLinked(boolean linked) {
        this.linked = linked;
    }

    public boolean isAccountNameLocked() {
        return accountNameLocked;
    }

    public void setAccountNameLocked(boolean accountNameLocked) {
        this.accountNameLocked = accountNameLocked;
    }

    public String getBankCode() {
        return bankCode;
    }

    public void setBankCode(String bankCode) {
        this.bankCode = bankCode;
    }

    public String getBankName() {
        return bankName;
    }

    public void setBankName(String bankName) {
        this.bankName = bankName;
    }

    public String getBankAccountNo() {
        return bankAccountNo;
    }

    public void setBankAccountNo(String bankAccountNo) {
        this.bankAccountNo = bankAccountNo;
    }

    public String getBankAccountName() {
        return bankAccountName;
    }

    public void setBankAccountName(String bankAccountName) {
        this.bankAccountName = bankAccountName;
    }

    public LocalDateTime getBankLinkedAt() {
        return bankLinkedAt;
    }

    public void setBankLinkedAt(LocalDateTime bankLinkedAt) {
        this.bankLinkedAt = bankLinkedAt;
    }

    public long getPendingDepositCount() {
        return pendingDepositCount;
    }

    public void setPendingDepositCount(long pendingDepositCount) {
        this.pendingDepositCount = pendingDepositCount;
    }

    public long getPendingWithdrawCount() {
        return pendingWithdrawCount;
    }

    public void setPendingWithdrawCount(long pendingWithdrawCount) {
        this.pendingWithdrawCount = pendingWithdrawCount;
    }

    public LocalDateTime getLastDepositAt() {
        return lastDepositAt;
    }

    public void setLastDepositAt(LocalDateTime lastDepositAt) {
        this.lastDepositAt = lastDepositAt;
    }

    public LocalDateTime getLastWithdrawAt() {
        return lastWithdrawAt;
    }

    public void setLastWithdrawAt(LocalDateTime lastWithdrawAt) {
        this.lastWithdrawAt = lastWithdrawAt;
    }

    public List<BankOptionVm> getBankOptions() {
        return bankOptions;
    }

    public void setBankOptions(List<BankOptionVm> bankOptions) {
        this.bankOptions = bankOptions == null ? new ArrayList<>() : bankOptions;
    }

    public String getMaskedBankAccountNo() {
        if (bankAccountNo == null || bankAccountNo.isBlank()) {
            return "------";
        }

        String raw = bankAccountNo.trim();

        if (raw.length() <= 4) {
            return raw;
        }

        return "•••• •••• " + raw.substring(raw.length() - 4);
    }

    public String getLinkedStatusText() {
        return linked ? "Đã liên kết" : "Chưa liên kết";
    }
}