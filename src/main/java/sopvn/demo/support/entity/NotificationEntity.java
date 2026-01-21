package sopvn.demo.support.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;
import java.time.LocalDateTime;

@Entity
@Table(name = "notifications", schema = "support")
@Data
@EntityListeners(AuditingEntityListener.class)
public class NotificationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "type",nullable = false, length = 50)
    private String type;

    @Column(name = "title",nullable = false, length = 200)
    private String title;

    @Column(name = "body",nullable = false, columnDefinition = "nvarchar(max)")
    private String body;

    @Column(name = "payload_json", columnDefinition = "nvarchar(max)")
    private String payloadJson;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}