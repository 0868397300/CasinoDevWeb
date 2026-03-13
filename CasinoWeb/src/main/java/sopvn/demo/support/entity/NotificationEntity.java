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

    public NotificationEntity() {
		super();
		// TODO Auto-generated constructor stub
	}

	public NotificationEntity(Long id, String type, String title, String body, String payloadJson,
			LocalDateTime createdAt) {
		super();
		this.id = id;
		this.type = type;
		this.title = title;
		this.body = body;
		this.payloadJson = payloadJson;
		this.createdAt = createdAt;
	}

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public String getType() {
		return type;
	}

	public void setType(String type) {
		this.type = type;
	}

	public String getTitle() {
		return title;
	}

	public void setTitle(String title) {
		this.title = title;
	}

	public String getBody() {
		return body;
	}

	public void setBody(String body) {
		this.body = body;
	}

	public String getPayloadJson() {
		return payloadJson;
	}

	public void setPayloadJson(String payloadJson) {
		this.payloadJson = payloadJson;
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