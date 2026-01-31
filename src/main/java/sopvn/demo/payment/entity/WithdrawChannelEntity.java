package sopvn.demo.payment.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.ColumnDefault;

@Entity
@Table(name = "withdraw_channels", schema = "payment")
@Data
public class WithdrawChannelEntity {

    public WithdrawChannelEntity() {
		super();
		// TODO Auto-generated constructor stub
	}

	public WithdrawChannelEntity(Long id, String code, String name, Boolean isActive) {
		super();
		this.id = id;
		this.code = code;
		this.name = name;
		this.isActive = isActive;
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

	public Boolean getIsActive() {
		return isActive;
	}

	public void setIsActive(Boolean isActive) {
		this.isActive = isActive;
	}

	@Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "code",nullable = false, unique = true, length = 30)
    private String code; // BANK, CRYPTO

    @Column(name = "name",nullable = false, length = 100)
    private String name;

    @Column(name = "is_active", nullable = false)
    @ColumnDefault("1")
    private Boolean isActive;
}