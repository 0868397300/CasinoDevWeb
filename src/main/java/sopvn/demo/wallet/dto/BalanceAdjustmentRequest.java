package sopvn.demo.wallet.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public class BalanceAdjustmentRequest {

    @NotNull(message = "Amount is required")
    @Min(value = 1, message = "Amount must be greater than 0")
    private Long amount;

    @NotBlank(message = "Type is required (CREDIT or DEBIT)")
    private String type; // CREDIT (Cộng), DEBIT (Trừ)

    @NotBlank(message = "Reason is required")
    private String reason; // Bắt buộc phải giải trình lý do

    // [MỚI] Mã giao dịch duy nhất từ phía Client (Frontend/App) gửi lên
    // Dùng để chống trùng lặp (Idempotency)
    private String transactionId;

    // --- Constructors ---
    public BalanceAdjustmentRequest() {
        super();
    }

    public BalanceAdjustmentRequest(Long amount, String type, String reason, String transactionId) {
        this.amount = amount;
        this.type = type;
        this.reason = reason;
        this.transactionId = transactionId;
    }

    // --- Getters & Setters ---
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

    public String getTransactionId() {
        return transactionId;
    }

    public void setTransactionId(String transactionId) {
        this.transactionId = transactionId;
    }
}