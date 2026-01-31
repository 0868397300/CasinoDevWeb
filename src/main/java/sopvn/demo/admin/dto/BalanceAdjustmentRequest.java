package sopvn.demo.admin.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class BalanceAdjustmentRequest {
    
    public BalanceAdjustmentRequest() {
		super();
		// TODO Auto-generated constructor stub
	}

	public BalanceAdjustmentRequest(
			@NotNull(message = "Amount is required") @Min(value = 1, message = "Amount must be greater than 0") Long amount,
			@NotBlank(message = "Type is required (CREDIT or DEBIT)") String type,
			@NotBlank(message = "Reason is required") String reason) {
		super();
		this.amount = amount;
		this.type = type;
		this.reason = reason;
	}

	public Long getAmount() {
		return amount;
	}

	public void setAmount(Long amount) {
		this.amount = amount;
	}

	public String getType() {
		return type;
	}

	public void setType(String type) {
		this.type = type;
	}

	public String getReason() {
		return reason;
	}

	public void setReason(String reason) {
		this.reason = reason;
	}

	@NotNull(message = "Amount is required")
    @Min(value = 1, message = "Amount must be greater than 0")
    private Long amount;

    @NotBlank(message = "Type is required (CREDIT or DEBIT)")
    private String type; // CREDIT (Cộng), DEBIT (Trừ)

    @NotBlank(message = "Reason is required")
    private String reason; // Bắt buộc phải giải trình lý do
}