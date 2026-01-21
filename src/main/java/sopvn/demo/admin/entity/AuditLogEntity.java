package sopvn.demo.admin.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;
import sopvn.demo.core.entity.UserEntity; // Import User từ Core

import java.time.LocalDateTime;

@Entity
@Table(name = "audit_logs", schema = "admin")
@Data
@EntityListeners(AuditingEntityListener.class)
public class AuditLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "actor_user_id", nullable = false)
    private UserEntity actor; // Người thực hiện hành động (Admin/System)

    @Column(name = "actor_role", nullable = false, length = 50)
    private String actorRole;

    @Column(name = "action",nullable = false, length = 80)
    private String action; // CREATE_USER, APPROVE_WITHDRAW...

    @Column(name = "target_type", nullable = false, length = 50)
    private String targetType; // USER, TRANSACTION, GAME...

    @Column(name = "target_id", nullable = false)
    private Long targetId;

    @Column(name = "meta_json", columnDefinition = "nvarchar(max)")
    private String metaJson; // Lưu chi tiết thay đổi dạng JSON

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}