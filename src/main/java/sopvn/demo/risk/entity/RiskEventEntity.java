package sopvn.demo.risk.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.ColumnDefault;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;
import sopvn.demo.core.entity.UserEntity;
import java.time.LocalDateTime;

@Entity
@Table(name = "risk_events", schema = "risk")
@Data
@EntityListeners(AuditingEntityListener.class)
public class RiskEventEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "rule_id", nullable = false)
    private RiskRuleEntity rule; 

    @Column(name = "severity",nullable = false, length = 10)
    private String severity; // LOW, MED, HIGH

    @Column(name = "status",nullable = false, length = 10)
    @ColumnDefault("'OPEN'")
    private String status; // OPEN, RESOLVED

    @Column(name = "meta_json", columnDefinition = "nvarchar(max)")
    private String metaJson;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}