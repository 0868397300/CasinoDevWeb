package sopvn.demo.game.entity;

import jakarta.persistence.*;
import lombok.Data;

@Entity
@Table(name = "game_tags", schema = "game")
@Data
public class GameTagEntity {

    public GameTagEntity() {
		super();
		// TODO Auto-generated constructor stub
	}

	public GameTagEntity(Long id, String code, String name, Integer active) {
		super();
		this.id = id;
		this.code = code;
		this.name = name;
		this.active = active;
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

	public Integer getActive() {
		return active;
	}

	public void setActive(Integer active) {
		this.active = active;
	}

	@Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "code",nullable = false, unique = true, length = 50)
    private String code;

    @Column(name = "name",nullable = false, length = 100)
    private String name;

    @Column(name = "active", nullable = false)
    private Integer active = 1;
}