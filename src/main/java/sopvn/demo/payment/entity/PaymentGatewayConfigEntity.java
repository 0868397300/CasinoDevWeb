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