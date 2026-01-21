package sopvn.demo.game.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.hibernate.annotations.ColumnDefault;

@Entity
@Table(name = "game_providers", schema = "game")
@Data
@EqualsAndHashCode(callSuper = true)
public class GameProviderEntity {
	
	@Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id")
    private Long id;

    @Column(name = "code",nullable = false, unique = true, length = 50)
    private String code;

    @Column(name = "name",nullable = false, length = 100)
    private String name;

    @Column(name = "website",length = 255)
    private String website;

    @Column(name = "logo_url", length = 500)
    private String logoUrl;
    
    @Column(name = "banner_url", length = 500)
    private String bannerUrl;

    @Column(name = "is_active")
    @ColumnDefault("1")
    private Boolean isActive;
}