package sopvn.demo.core.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "user_devices", schema = "core")
@Data
@EntityListeners(AuditingEntityListener.class)
public class UserDeviceEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO) // SQL Server: default NEWSEQUENTIALID()
    @Column(name = "id")
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;

    @Column(name = "device_fingerprint", nullable = false, length = 128)
    private String deviceFingerprint;

    @Column(name = "platform",nullable = false, length = 20)
    private String platform; // WEB, ANDROID, IOS

    @LastModifiedDate // Map với last_seen_at
    @Column(name = "last_seen_at", nullable = false)
    private LocalDateTime lastSeenAt;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}