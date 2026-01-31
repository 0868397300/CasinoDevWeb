package sopvn.demo.game.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.ColumnDefault;

@Entity
@Table(name = "game_types", schema = "game")
@Data
public class GameTypeEntity {

    public GameTypeEntity() {
		super();
		// TODO Auto-generated constructor stub
	}

	public GameTypeEntity(Long id, String code, String name, String description, Boolean isActive) {
		super();
		this.id = id;
		this.code = code;
		this.name = name;
		this.description = description;
		this.isActive = isActive;
	}

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public String getCode() {
		return code;
	}

	public void setCode(String code) {
		this.code = code;
	}

	public String getName() {
		return name;
	}

	public void setName(String name) {
		this.name = name;
	}

	public String getDescription() {
		return description;
	}

	public void setDescription(String description) {
		this.description = description;
	}

	public Boolean getIsActive() {
		return isActive;
	}

	public void setIsActive(Boolean isActive) {
		this.isActive = isActive;
	}

	@Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "code",nullable = false, unique = true, length = 50)
    private String code; // SLOTS, LIVE_CASINO, MINIGAME

    @Column(name = "name",nullable = false, length = 100)
    private String name;

    @Column(name = "description",length = 500)
    private String description;

    @Column(name = "is_active", nullable = false)
    @ColumnDefault("1")
    private Boolean isActive;
}