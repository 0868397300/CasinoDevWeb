package sopvn.demo.payment.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.ColumnDefault;
import sopvn.demo.core.entity.UserEntity;

import java.time.LocalDateTime;

@Entity
@Table(name = "withdraw_requests", schema = "payment")
public class WithdrawRequestEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "channel_id", nullable = false)
    private WithdrawChannelEntity channel;

    @Column(name = "amount_chip", nullable = false)
    private Long amountChip;

    @Column(name = "status", nullable = false, length = 30)
    @ColumnDefault("'PENDING_REVIEW'")
    private String status;

    @Column(name = "note", length = 400)
    private String note;

    @Column(name = "bank_code", length = 50)
    private String bankCode;

    @Column(name = "bank_name", length = 100)
    private String bankName;

    @Column(name = "bank_account_no", length = 50)
    private String bankAccountNo;

    @Column(name = "bank_account_name", length = 120)
    private String bankAccountName;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "decided_at")
    private LocalDateTime decidedAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public UserEntity getUser() {
        return user;
    }

    public void setUser(UserEntity user) {
        this.user = user;
    }

    public WithdrawChannelEntity getChannel() {
        return channel;
    }

    public void setChannel(WithdrawChannelEntity channel) {
        this.channel = channel;
    }

    public Long getAmountChip() {
        return amountChip;
    }

    public void setAmountChip(Long amountChip) {
        this.amountChip = amountChip;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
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

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getDecidedAt() {
        return decidedAt;
    }

    public void setDecidedAt(LocalDateTime decidedAt) {
        this.decidedAt = decidedAt;
    }

    @Transient
    public String getBankDisplayText() {
        String bank = bankName == null ? "" : bankName;
        String no = bankAccountNo == null ? "" : bankAccountNo;
        String owner = bankAccountName == null ? "" : bankAccountName;
        String joined = String.join(" | ", bank, no, owner).trim();
        return joined.replaceAll("^(\\s*\\|\\s*)+|(\\s*\\|\\s*)+$", "");
    }
}
