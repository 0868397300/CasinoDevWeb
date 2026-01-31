package sopvn.demo.support.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

@Entity
@Table(name = "ticket_messages", schema = "support")
@Data
@EntityListeners(AuditingEntityListener.class)
public class TicketMessageEntity {

    public TicketMessageEntity() {
		super();
		// TODO Auto-generated constructor stub
	}

	public TicketMessageEntity(Long id, SupportTicketEntity ticket, String senderType, String message,
			LocalDateTime createdAt) {
		super();
		this.id = id;
		this.ticket = ticket;
		this.senderType = senderType;
		this.message = message;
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

	public String getSenderType() {
		return senderType;
	}

	public void setSenderType(String senderType) {
		this.senderType = senderType;
	}

	public String getMessage() {
		return message;
	}

	public void setMessage(String message) {
		this.message = message;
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

    @Column(name = "sender_type", nullable = false, length = 10)
    private String senderType; // USER, ADMIN

    @Column(name = "message",nullable = false, columnDefinition = "nvarchar(max)")
    private String message;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}