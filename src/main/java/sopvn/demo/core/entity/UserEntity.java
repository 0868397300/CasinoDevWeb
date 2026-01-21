// File: src/main/java/sopvn/demo/core/entity/UserEntity.java
package sopvn.demo.core.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.ColumnDefault;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "users", schema = "core",
       uniqueConstraints = {
           @UniqueConstraint(name = "UX_users_username", columnNames = "username"),
           @UniqueConstraint(name = "UQ_users_public_id", columnNames = "public_id"),
           @UniqueConstraint(name = "UX_users_email", columnNames = "email"),
           @UniqueConstraint(name = "UX_users_phone", columnNames = "phone")
       })
@Data
@EntityListeners(AuditingEntityListener.class) // Quan trọng: Để tự động điền ngày giờ
@NoArgsConstructor
@AllArgsConstructor
public class UserEntity { // Đã bỏ extends BaseEntity

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "public_id", nullable = false, unique = true)
    private UUID publicId = UUID.randomUUID();

    @Column(name = "username",nullable = false, unique = true, length = 50)
    private String username;

    @Column(name = "email",length = 254)
    private String email;

    @Column(name = "phone",length = 20)
    private String phone;

    @Column(name = "status",nullable = false, length = 20)
    @ColumnDefault("'ACTIVE'")
    private String status = "ACTIVE";

    @Column(name = "last_login_at")
    private LocalDateTime lastLoginAt;

    // --- KHAI BÁO THỦ CÔNG 2 CỘT NGÀY GIỜ ---
    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
    
    // Roles mapping
    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(
        name = "user_roles", schema = "core",
        joinColumns = @JoinColumn(name = "user_id"),
        inverseJoinColumns = @JoinColumn(name = "role_id")
    )
    private java.util.Set<RoleEntity> roles = new java.util.HashSet<>();
}