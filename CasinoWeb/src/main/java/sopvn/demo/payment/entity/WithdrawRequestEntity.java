package sopvn.demo.payment.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.ColumnDefault;
import sopvn.demo.core.entity.UserEntity;
import java.time.LocalDateTime;

@Entity
@Table(name = "withdraw_requests", schema = "payment")
@Data
public class WithdrawRequestEntity {

    public WithdrawRequestEntity() {
		super();
		// TODO Auto-generated constructor stub
	}

	public WithdrawRequestEntity(Long id, UserEntity user, WithdrawChannelEntity channel, Long amountChip,
			String status, String note, LocalDateTime createdAt, LocalDateTime decidedAt) {
		super();
		this.id = id;
		this.user = user;
		this.channel = channel;
		this.amountChip = amountChip;
		this.status = status;
		this.note = note;
		this.createdAt = createdAt;
		this.decidedAt = decidedAt;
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

	public WithdrawChannelEntity getChannel() {
		return channel;
	}

	public void setChannel(WithdrawChannelEntity channel) {
		this.channel = channel;
	}

	public Long getAmountChip() {
		return amountChip;
	}

	public void setAmountChip(Long amountChip) {
		this.amountChip = amountChip;
	}

	public String getStatus() {
		return status;
	}

	public void setStatus(String status) {
		this.status = status;
	}

	public String getNote() {
		return note;
	}

	public void setNote(String note) {
		this.note = note;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(LocalDateTime createdAt) {
		this.createdAt = createdAt;
	}

	public LocalDateTime getDecidedAt() {
		return decidedAt;
	}

	public void setDecidedAt(LocalDateTime decidedAt) {
		this.decidedAt = decidedAt;
	}

	@Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;
    

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "channel_id", nullable = false)
    private WithdrawChannelEntity channel;


    @Column(name = "amount_chip", nullable = false)
    private Long amountChip; // Rút chip ảo

    @Column(name = "status",nullable = false, length = 30)
    @ColumnDefault("'PENDING_REVIEW'")
    private String status; 

    @Column(name = "note",length = 400)
    private String note;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "decided_at")
    private LocalDateTime decidedAt;
}