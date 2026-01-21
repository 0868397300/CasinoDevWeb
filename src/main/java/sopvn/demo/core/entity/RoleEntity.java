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

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "code",nullable = false, length = 50)
    private String code; // ROLE_USER, ROLE_ADMIN

    @Column(name = "name",nullable = false, length = 100)
    private String name;
}