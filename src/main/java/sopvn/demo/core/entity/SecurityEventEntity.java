package sopvn.demo.core.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;
import java.time.LocalDateTime;

@Entity
@Table(name = "security_events", schema = "core")
@Data
@EntityListeners(AuditingEntityListener.class)
public class SecurityEventEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private UserEntity user;

    @Column(name = "type",nullable = false, length = 50)
    private String type; // LOGIN_SUCCESS, LOGIN_FAILED, PASSWORD_CHANGE

    @Column(name = "ip",length = 64)
    private String ip;

    @Column(name = "user_agent", length = 400)
    private String userAgent;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}