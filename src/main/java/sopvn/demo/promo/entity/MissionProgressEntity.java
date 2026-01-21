package sopvn.demo.promo.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.ColumnDefault;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;
import sopvn.demo.core.entity.UserEntity;
import java.time.LocalDateTime;

@Entity
@Table(name = "mission_progress", schema = "promo",
       uniqueConstraints = @UniqueConstraint(columnNames = {"mission_id", "user_id"}))
@Data
@EntityListeners(AuditingEntityListener.class)
public class MissionProgressEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "mission_id", nullable = false)
    private MissionEntity mission;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;

    @Column(name = "progress_json", nullable = false, columnDefinition = "nvarchar(max)")
    private String progressJson;

    @Column(name = "status",nullable = false, length = 15)
    @ColumnDefault("'IN_PROGRESS'")
    private String status;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}