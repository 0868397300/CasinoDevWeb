package sopvn.demo.support.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.ColumnDefault;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;
import sopvn.demo.core.entity.UserEntity;

import java.time.LocalDateTime;

@Entity
@Table(name = "support_tickets", schema = "support")
@Data
@EntityListeners(AuditingEntityListener.class)
public class SupportTicketEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;

    @Column(name = "category",nullable = false, length = 50)
    private String category;

    @Column(name = "subject",nullable = false, length = 200)
    private String subject;

    @Column(name = "status",nullable = false, length = 20)
    @ColumnDefault("'OPEN'")
    private String status; // OPEN, RESOLVED

    @Column(name = "priority",nullable = false, length = 10)
    @ColumnDefault("'LOW'")
    private String priority;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "closed_at")
    private LocalDateTime closedAt;
}