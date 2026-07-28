package sopvn.demo.support.entity;

import jakarta.persistence.*;

import lombok.Data;
import org.hibernate.annotations.ColumnDefault;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;
import sopvn.demo.core.entity.UserEntity;
import java.util.List;
import java.time.LocalDateTime;

@Entity
@Table(name = "support_tickets", schema = "support")
@Data
@EntityListeners(AuditingEntityListener.class)
public class SupportTicketEntity {

    public SupportTicketEntity() {
		super();
		// TODO Auto-generated constructor stub
	}

	public SupportTicketEntity(Long id, UserEntity user, String category, String subject, String status,
			String priority, LocalDateTime createdAt, LocalDateTime closedAt) {
		super();
		this.id = id;
		this.user = user;
		this.category = category;
		this.subject = subject;
		this.status = status;
		this.priority = priority;
		this.createdAt = createdAt;
		this.closedAt = closedAt;
	}

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public UserEntity getUser() {
		return user;
	}

	public void setUser(UserEntity user) {
		this.user = user;
	}

	public String getCategory() {
		return category;
	}

	public void setCategory(String category) {
		this.category = category;
	}

	public String getSubject() {
		return subject;
	}

	public void setSubject(String subject) {
		this.subject = subject;
	}

	public String getStatus() {
		return status;
	}

	public void setStatus(String status) {
		this.status = status;
	}

	public String getPriority() {
		return priority;
	}

	public void setPriority(String priority) {
		this.priority = priority;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(LocalDateTime createdAt) {
		this.createdAt = createdAt;
	}

	public LocalDateTime getClosedAt() {
		return closedAt;
	}

	public void setClosedAt(LocalDateTime closedAt) {
		this.closedAt = closedAt;
	}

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
    
    
    @OneToMany(
            mappedBy = "ticket",
            fetch = FetchType.LAZY,
            cascade = CascadeType.ALL
    )
    private List<TicketAttachmentEntity> attachments;
    
}