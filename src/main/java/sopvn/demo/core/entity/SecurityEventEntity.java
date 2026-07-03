package sopvn.demo.core.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;
import java.time.LocalDateTime;

@Entity
@Table(name = "security_events", schema = "core")
@Data
@EntityListeners(AuditingEntityListener.class)
public class SecurityEventEntity {

    public SecurityEventEntity() {
		super();
		// TODO Auto-generated constructor stub
	}

	public SecurityEventEntity(Long id, UserEntity user, String type, String ip, String userAgent,
			LocalDateTime createdAt) {
		super();
		this.id = id;
		this.user = user;
		this.type = type;
		this.ip = ip;
		this.userAgent = userAgent;
		this.createdAt = createdAt;
	}

	@Transient
	private String browser ; 
	
	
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

	public String getType() {
		return type;
	}

	public void setType(String type) {
		this.type = type;
	}

	public String getIp() {
		return ip;
	}

	public void setIp(String ip) {
		this.ip = ip;
	}

	public String getUserAgent() {
		return userAgent;
	}

	public void setUserAgent(String userAgent) {
		this.userAgent = userAgent;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(LocalDateTime createdAt) {
		this.createdAt = createdAt;
	}

	public String getBrowser() {
		return browser ; 
	}
	
	public void setBrowser(String browser) {
		this.browser = browser ; 
	}
	
	
	@Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;


	
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private UserEntity user;

    @Column(name = "type",nullable = false, length = 50)
    private String type; // LOGIN_SUCCESS, LOGIN_FAILED, PASSWORD_CHANGE

    @Column(name = "ip",length = 64)
    private String ip;

    @Column(name = "user_agent", length = 400)
    private String userAgent;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
    
    
    
    
    
    
}