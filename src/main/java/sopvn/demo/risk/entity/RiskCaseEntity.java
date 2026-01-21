package sopvn.demo.risk.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.ColumnDefault;
import sopvn.demo.core.entity.UserEntity;
import java.time.LocalDateTime;

@Entity
@Table(name = "risk_cases", schema = "risk")
@Data
public class RiskCaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "risk_event_id", nullable = false, unique = true)
    private RiskEventEntity riskEvent;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_admin_id")
    private UserEntity assignedAdmin;

    @Column(name = "status",nullable = false, length = 15)
    @ColumnDefault("'OPEN'")
    private String status;

    @Column(name = "resolution",length = 500)
    private String resolution;

    @Column(name = "closed_at")
    private LocalDateTime closedAt;
}