package sopvn.demo.support.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;
import java.time.LocalDateTime;

@Entity
@Table(name = "ticket_attachments", schema = "support")
@Data
@EntityListeners(AuditingEntityListener.class)
public class TicketAttachmentEntity {

    public TicketAttachmentEntity() {
		super();
		// TODO Auto-generated constructor stub
	}

	public TicketAttachmentEntity(Long id, SupportTicketEntity ticket, String fileUrl, LocalDateTime createdAt) {
		super();
		this.id = id;
		this.ticket = ticket;
		this.fileUrl = fileUrl;
		this.createdAt = createdAt;
	}

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public SupportTicketEntity getTicket() {
		return ticket;
	}

	public void setTicket(SupportTicketEntity ticket) {
		this.ticket = ticket;
	}

	public String getFileUrl() {
		return fileUrl;
	}

	public void setFileUrl(String fileUrl) {
		this.fileUrl = fileUrl;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(LocalDateTime createdAt) {
		this.createdAt = createdAt;
	}

	@Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ticket_id", nullable = false)
    private SupportTicketEntity ticket;

    @Column(name = "file_url", nullable = false, length = 500)
    private String fileUrl;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}