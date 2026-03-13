package sopvn.demo.core.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "roles", schema = "core",
       uniqueConstraints = @UniqueConstraint(name = "UX_roles_code", columnNames = "code"))
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RoleEntity {

    public RoleEntity() {
		super();
		// TODO Auto-generated constructor stub
	}

	public RoleEntity(Long id, String code, String name) {
		super();
		this.id = id;
		this.code = code;
		this.name = name;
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

	@Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "code",nullable = false, length = 50)
    private String code; // ROLE_USER, ROLE_ADMIN

    @Column(name = "name",nullable = false, length = 100)
    private String name;
}