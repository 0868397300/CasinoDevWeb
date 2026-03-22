package sopvn.demo.payment.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.ColumnDefault;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "deposit_packages", schema = "payment")
@Data
@EntityListeners(AuditingEntityListener.class)
public class DepositPackageEntity {
	public DepositPackageEntity() {
		super();
		// TODO Auto-generated constructor stub
	}

	public DepositPackageEntity(Long id, String code, String name, BigDecimal priceAmount, Long chipAmount,
			Long bonusChip, Boolean isActive, LocalDateTime createdAt) {
		super();
		this.id = id;
		this.code = code;
		this.name = name;
		this.priceAmount = priceAmount;
		this.chipAmount = chipAmount;
		this.bonusChip = bonusChip;
		this.isActive = isActive;
		this.createdAt = createdAt;
	}

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public String getCode() {
		return code;
	}

	public void setCode(String code) {
		this.code = code;
	}

	public String getName() {
		return name;
	}

	public void setName(String name) {
		this.name = name;
	}

	public BigDecimal getPriceAmount() {
		return priceAmount;
	}

	public void setPriceAmount(BigDecimal priceAmount) {
		this.priceAmount = priceAmount;
	}

	public Long getChipAmount() {
		return chipAmount;
	}

	public void setChipAmount(Long chipAmount) {
		this.chipAmount = chipAmount;
	}

	public Long getBonusChip() {
		return bonusChip;
	}

	public void setBonusChip(Long bonusChip) {
		this.bonusChip = bonusChip;
	}

	public Boolean getIsActive() {
		return isActive;
	}

	public void setIsActive(Boolean isActive) {
		this.isActive = isActive;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(LocalDateTime createdAt) {
		this.createdAt = createdAt;
	}

	@Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id")
    private Long id;

    @Column(name = "code",nullable = false, unique = true, length = 50)
    private String code;

    @Column(name = "name",nullable = false, length = 100)
    private String name;

    @Column(name = "price_amount", nullable = false, precision = 18, scale = 2)
    private BigDecimal priceAmount; // Giá tiền thật (VND)

    @Column(name = "chip_amount", nullable = false)
    private Long chipAmount; // Số chip nhận được

    @Column(name = "bonus_chip", nullable = false)
    @ColumnDefault("0")
    private Long bonusChip;

    @Column(name = "is_active", nullable = false)
    @ColumnDefault("1")
    private Boolean isActive;
    
    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}