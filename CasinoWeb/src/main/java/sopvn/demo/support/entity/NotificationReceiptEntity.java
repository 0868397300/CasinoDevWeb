package sopvn.demo.support.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.ColumnDefault;
import sopvn.demo.core.entity.UserEntity; // Import User từ Core

import java.io.Serializable;
import java.time.LocalDateTime;

@Entity
@Table(name = "notification_receipts", schema = "support")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class NotificationReceiptEntity {

    public NotificationReceiptEntity() {
		super();
		// TODO Auto-generated constructor stub
	}

	public NotificationReceiptEntity(NotificationReceiptId id, NotificationEntity notification, UserEntity user,
			Boolean isRead, LocalDateTime readAt) {
		super();
		this.id = id;
		this.notification = notification;
		this.user = user;
		this.isRead = isRead;
		this.readAt = readAt;
	}

	public NotificationReceiptId getId() {
		return id;
	}

	public void setId(NotificationReceiptId id) {
		this.id = id;
	}

	public NotificationEntity getNotification() {
		return notification;
	}

	public void setNotification(NotificationEntity notification) {
		this.notification = notification;
	}

	public UserEntity getUser() {
		return user;
	}

	public void setUser(UserEntity user) {
		this.user = user;
	}

	public Boolean getIsRead() {
		return isRead;
	}

	public void setIsRead(Boolean isRead) {
		this.isRead = isRead;
	}

	public LocalDateTime getReadAt() {
		return readAt;
	}

	public void setReadAt(LocalDateTime readAt) {
		this.readAt = readAt;
	}

	@EmbeddedId
    private NotificationReceiptId id;

    // Quan hệ ManyToOne mapping vào phần key "notificationId"
    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("notificationId")
    @JoinColumn(name = "notification_id", nullable = false)
    private NotificationEntity notification;

    // Quan hệ ManyToOne mapping vào phần key "userId"
    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("userId")
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;

    @Column(name = "is_read", nullable = false)
    @ColumnDefault("0")
    private Boolean isRead = false;

    @Column(name = "read_at")
    private LocalDateTime readAt;

    // --- Class định nghĩa Khóa chính phức hợp (Composite Key) ---
    @Embeddable
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @EqualsAndHashCode
    public static class NotificationReceiptId implements Serializable {
        
        @Column(name = "notification_id")
        private Long notificationId;

        @Column(name = "user_id")
        private Long userId;
    }
}