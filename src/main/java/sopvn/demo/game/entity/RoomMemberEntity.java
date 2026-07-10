package sopvn.demo.game.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;
import sopvn.demo.core.entity.UserEntity;
import java.time.LocalDateTime;

@Entity
@Table(name = "room_members", schema = "game")
@Data
@EntityListeners(AuditingEntityListener.class)
public class RoomMemberEntity {

    public RoomMemberEntity() {
		super();
		// TODO Auto-generated constructor stub
	}

	public RoomMemberEntity(Long id, GameRoomEntity room, UserEntity user, Integer seatNo, LocalDateTime joinedAt,
			LocalDateTime leftAt) {
		super();
		this.id = id;
		this.room = room;
		this.user = user;
		this.seatNo = seatNo;
		this.joinedAt = joinedAt;
		this.leftAt = leftAt;
		this.lastSeenAt = joinedAt;
	}

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public GameRoomEntity getRoom() {
		return room;
	}

	public void setRoom(GameRoomEntity room) {
		this.room = room;
	}

	public UserEntity getUser() {
		return user;
	}

	public void setUser(UserEntity user) {
		this.user = user;
	}

	public Integer getSeatNo() {
		return seatNo;
	}

	public void setSeatNo(Integer seatNo) {
		this.seatNo = seatNo;
	}

	public LocalDateTime getJoinedAt() {
		return joinedAt;
	}

	public void setJoinedAt(LocalDateTime joinedAt) {
		this.joinedAt = joinedAt;
	}

	public LocalDateTime getLeftAt() {
		return leftAt;
	}

	public void setLeftAt(LocalDateTime leftAt) {
		this.leftAt = leftAt;
	}

	public LocalDateTime getLastSeenAt() {
		return lastSeenAt;
	}

	public void setLastSeenAt(LocalDateTime lastSeenAt) {
		this.lastSeenAt = lastSeenAt;
	}

    @PrePersist
    public void prePersist() {
        LocalDateTime now = LocalDateTime.now();
        if (joinedAt == null) {
            joinedAt = now;
        }
        if (lastSeenAt == null) {
            lastSeenAt = joinedAt;
        }
    }

	@Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "room_id", nullable = false)
    private GameRoomEntity room;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;

    @Column(name = "seat_no")
    private Integer seatNo;

    @CreatedDate
    @Column(name = "joined_at", nullable = false, updatable = false)
    private LocalDateTime joinedAt;

    @Column(name = "left_at")
    private LocalDateTime leftAt;

    @Column(name = "last_seen_at", nullable = false)
    private LocalDateTime lastSeenAt;
}