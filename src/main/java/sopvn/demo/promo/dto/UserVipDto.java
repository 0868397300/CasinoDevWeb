package sopvn.demo.promo.dto;

import java.time.LocalDateTime;

public class UserVipDto {
    private Long userId;
    private String username;
    private String email;
    private Long vipPoints;
    private String vipTierName;
    private String vipTierCode;
    private LocalDateTime updatedAt;
    private Long totalDeposit;
    private Long totalBet;

    public UserVipDto() {}

    public UserVipDto(Long userId, String username, String email, Long vipPoints, String vipTierName, String vipTierCode, LocalDateTime updatedAt, Long totalDeposit, Long totalBet) {
        this.userId = userId;
        this.username = username;
        this.email = email;
        this.vipPoints = vipPoints;
        this.vipTierName = vipTierName;
        this.vipTierCode = vipTierCode;
        this.updatedAt = updatedAt;
        this.totalDeposit = totalDeposit;
        this.totalBet = totalBet;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public Long getVipPoints() {
        return vipPoints;
    }

    public void setVipPoints(Long vipPoints) {
        this.vipPoints = vipPoints;
    }

    public String getVipTierName() {
        return vipTierName;
    }

    public void setVipTierName(String vipTierName) {
        this.vipTierName = vipTierName;
    }

    public String getVipTierCode() {
        return vipTierCode;
    }

    public void setVipTierCode(String vipTierCode) {
        this.vipTierCode = vipTierCode;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    public Long getTotalDeposit() {
        return totalDeposit;
    }

    public void setTotalDeposit(Long totalDeposit) {
        this.totalDeposit = totalDeposit;
    }

    public Long getTotalBet() {
        return totalBet;
    }

    public void setTotalBet(Long totalBet) {
        this.totalBet = totalBet;
    }
}
