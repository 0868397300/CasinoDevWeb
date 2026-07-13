package sopvn.demo.payment.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.ColumnDefault;
import sopvn.demo.core.entity.UserEntity;
import sopvn.demo.promo.entity.PromotionEntity;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "deposit_orders", schema = "payment")
@Data
public class DepositOrderEntity {

    public DepositOrderEntity() {
		super();
		// TODO Auto-generated constructor stub
	}

	public DepositOrderEntity(Long id, UserEntity user, DepositPackageEntity depositPackage, String orderCode,
			BigDecimal amount, String status, String gateway, LocalDateTime createdAt, LocalDateTime completedAt) {
		super();
		this.id = id;
		this.user = user;
		this.depositPackage = depositPackage;
		this.orderCode = orderCode;
		this.amount = amount;
		this.status = status;
		this.gateway = gateway;
		this.createdAt = createdAt;
		this.completedAt = completedAt;
	}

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

	public DepositPackageEntity getDepositPackage() {
		return depositPackage;
	}

	public void setDepositPackage(DepositPackageEntity depositPackage) {
		this.depositPackage = depositPackage;
	}

	public String getOrderCode() {
		return orderCode;
	}

	public void setOrderCode(String orderCode) {
		this.orderCode = orderCode;
	}

	public BigDecimal getAmount() {
		return amount;
	}

	public void setAmount(BigDecimal amount) {
		this.amount = amount;
	}

	public String getStatus() {
		return status;
	}

	public void setStatus(String status) {
		this.status = status;
	}

	public String getGateway() {
		return gateway;
	}

	public void setGateway(String gateway) {
		this.gateway = gateway;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(LocalDateTime createdAt) {
		this.createdAt = createdAt;
	}

	public LocalDateTime getCompletedAt() {
		return completedAt;
	}

	public void setCompletedAt(LocalDateTime completedAt) {
		this.completedAt = completedAt;
	}

	public PromotionEntity getSelectedPromotion() {
		return selectedPromotion;
	}

	public void setSelectedPromotion(PromotionEntity selectedPromotion) {
		this.selectedPromotion = selectedPromotion;
	}

	public String getVnpTransactionNo() {
		return vnpTransactionNo;
	}

	public void setVnpTransactionNo(String vnpTransactionNo) {
		this.vnpTransactionNo = vnpTransactionNo;
	}

	public String getBankCode() {
		return bankCode;
	}

	public void setBankCode(String bankCode) {
		this.bankCode = bankCode;
	}

	public LocalDateTime getPayDate() {
		return payDate;
	}

	public void setPayDate(LocalDateTime payDate) {
		this.payDate = payDate;
	}

	@Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "package_id")
    private DepositPackageEntity depositPackage;

    @Column(name = "order_code", nullable = false, unique = true, length = 60)
    private String orderCode;

    // Amount là tiền thật (VND) -> Decimal(18,2)
    @Column(name = "amount",nullable = false, precision = 18, scale = 2)
    private BigDecimal amount;

    @Column(name = "status",nullable = false, length = 20)
    @ColumnDefault("'PENDING'")
    private String status; // PENDING, SUCCESS, FAILED, EXPIRED

    @Column(name = "gateway",nullable = false, length = 30)
    @ColumnDefault("'VNPAY_SANDBOX'")
    private String gateway;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "selected_promotion_id")
    private PromotionEntity selectedPromotion;

    @Column(name = "vnp_transaction_no", length = 50)
    private String vnpTransactionNo;

    @Column(name = "bank_code", length = 30)
    private String bankCode;

    @Column(name = "pay_date")
    private LocalDateTime payDate;
}