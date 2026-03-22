package sopvn.demo.wallet.dto;

import lombok.Data;
import java.math.BigDecimal; // Lưu ý: Dù DB là Long (chip), DTO có thể dùng BigDecimal để format nếu cần, nhưng ở đây ta giữ Long cho đồng bộ
import java.time.LocalDateTime;

@Data
public class WalletSummaryDto {
    public WalletSummaryDto() {
		super();
		// TODO Auto-generated constructor stub
	}
	public Long getWalletId() {
		return walletId;
	}
	public void setWalletId(Long walletId) {
		this.walletId = walletId;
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
	public Long getAvailableBalance() {
		return availableBalance;
	}
	public void setAvailableBalance(Long availableBalance) {
		this.availableBalance = availableBalance;
	}
	public Long getHeldBalance() {
		return heldBalance;
	}
	public void setHeldBalance(Long heldBalance) {
		this.heldBalance = heldBalance;
	}
	public Long getLifetimeEarned() {
		return lifetimeEarned;
	}
	public void setLifetimeEarned(Long lifetimeEarned) {
		this.lifetimeEarned = lifetimeEarned;
	}
	public String getStatus() {
		return status;
	}
	public void setStatus(String status) {
		this.status = status;
	}
	public LocalDateTime getLastUpdated() {
		return lastUpdated;
	}
	public void setLastUpdated(LocalDateTime lastUpdated) {
		this.lastUpdated = lastUpdated;
	}
	private Long walletId;
    private Long userId;
    private String username;
    private String email;
    private Long availableBalance;
    private Long heldBalance;
    private Long lifetimeEarned;
    private String status; // ACTIVE, LOCKED
    private LocalDateTime lastUpdated;
}