package sopvn.demo.wallet.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Kết quả đối soát tại đúng thời điểm snapshot. */
public class BalanceSnapshotDto {
    private Long id;
    private Long walletId;
    private String username;
    private String email;
    private LocalDate asOfDate;
    private Long availableBalance;
    private Long heldBalance;
    private LocalDateTime createdAt;

    // Ledger net đại diện cho số dư khả dụng tại thời điểm snapshot.
    private Long ledgerSum;
    private Long availableDifference;

    // Tổng các wallet_holds còn hiệu lực tại thời điểm snapshot.
    private Long activeHoldSum;
    private Long heldDifference;

    private Boolean hasDiscrepancy;

    public BalanceSnapshotDto() {}

    public BalanceSnapshotDto(Long id, Long walletId, String username, String email,
                              LocalDate asOfDate, Long availableBalance, Long heldBalance,
                              LocalDateTime createdAt, Long ledgerSum, Long availableDifference,
                              Long activeHoldSum, Long heldDifference, Boolean hasDiscrepancy) {
        this.id = id;
        this.walletId = walletId;
        this.username = username;
        this.email = email;
        this.asOfDate = asOfDate;
        this.availableBalance = availableBalance;
        this.heldBalance = heldBalance;
        this.createdAt = createdAt;
        this.ledgerSum = ledgerSum;
        this.availableDifference = availableDifference;
        this.activeHoldSum = activeHoldSum;
        this.heldDifference = heldDifference;
        this.hasDiscrepancy = hasDiscrepancy;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getWalletId() { return walletId; }
    public void setWalletId(Long walletId) { this.walletId = walletId; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public LocalDate getAsOfDate() { return asOfDate; }
    public void setAsOfDate(LocalDate asOfDate) { this.asOfDate = asOfDate; }
    public Long getAvailableBalance() { return availableBalance; }
    public void setAvailableBalance(Long availableBalance) { this.availableBalance = availableBalance; }
    public Long getHeldBalance() { return heldBalance; }
    public void setHeldBalance(Long heldBalance) { this.heldBalance = heldBalance; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public Long getLedgerSum() { return ledgerSum; }
    public void setLedgerSum(Long ledgerSum) { this.ledgerSum = ledgerSum; }
    public Long getAvailableDifference() { return availableDifference; }
    public void setAvailableDifference(Long availableDifference) { this.availableDifference = availableDifference; }
    public Long getActiveHoldSum() { return activeHoldSum; }
    public void setActiveHoldSum(Long activeHoldSum) { this.activeHoldSum = activeHoldSum; }
    public Long getHeldDifference() { return heldDifference; }
    public void setHeldDifference(Long heldDifference) { this.heldDifference = heldDifference; }
    public Boolean getHasDiscrepancy() { return hasDiscrepancy; }
    public Boolean isHasDiscrepancy() { return hasDiscrepancy; }
    public void setHasDiscrepancy(Boolean hasDiscrepancy) { this.hasDiscrepancy = hasDiscrepancy; }
}
