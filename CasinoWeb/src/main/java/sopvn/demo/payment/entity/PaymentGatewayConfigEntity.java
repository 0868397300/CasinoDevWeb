package sopvn.demo.payment.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;
import java.time.LocalDateTime;

@Entity
@Table(name = "payment_gateway_configs", schema = "payment")
@Data
@EntityListeners(AuditingEntityListener.class)
public class PaymentGatewayConfigEntity {

    public PaymentGatewayConfigEntity() {
		super();
		// TODO Auto-generated constructor stub
	}

	public PaymentGatewayConfigEntity(Long id, String gateway, String mode, String merchantCode, String secret,
			String returnUrl, String ipnUrl, LocalDateTime createdAt) {
		super();
		this.id = id;
		this.gateway = gateway;
		this.mode = mode;
		this.merchantCode = merchantCode;
		this.secret = secret;
		this.returnUrl = returnUrl;
		this.ipnUrl = ipnUrl;
		this.createdAt = createdAt;
	}

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public String getGateway() {
		return gateway;
	}

	public void setGateway(String gateway) {
		this.gateway = gateway;
	}

	public String getMode() {
		return mode;
	}

	public void setMode(String mode) {
		this.mode = mode;
	}

	public String getMerchantCode() {
		return merchantCode;
	}

	public void setMerchantCode(String merchantCode) {
		this.merchantCode = merchantCode;
	}

	public String getSecret() {
		return secret;
	}

	public void setSecret(String secret) {
		this.secret = secret;
	}

	public String getReturnUrl() {
		return returnUrl;
	}

	public void setReturnUrl(String returnUrl) {
		this.returnUrl = returnUrl;
	}

	public String getIpnUrl() {
		return ipnUrl;
	}

	public void setIpnUrl(String ipnUrl) {
		this.ipnUrl = ipnUrl;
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

    @Column(name = "gateway",nullable = false, length = 30)
    private String gateway; // VNPAY, MOMO

    @Column(name = "mode",nullable = false, length = 10)
    private String mode; // SANDBOX, PROD

    @Column(name = "merchant_code", nullable = false, length = 50)
    private String merchantCode;

    @Column(name = "secret",nullable = false, length = 200)
    private String secret;

    @Column(name = "return_url", nullable = false, length = 500)
    private String returnUrl;

    @Column(name = "ipn_url", nullable = false, length = 500)
    private String ipnUrl;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}