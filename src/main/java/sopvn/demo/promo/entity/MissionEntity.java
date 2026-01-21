package sopvn.demo.promo.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.ColumnDefault;

@Entity
@Table(name = "missions", schema = "promo")
@Data
public class MissionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "code",nullable = false, unique = true, length = 50)
    private String code;

    @Column(name = "name",nullable = false, length = 150)
    private String name;

    @Column(name = "thumbnail_url", length = 500)
    private String thumbnailUrl;

    @Column(name = "banner_url", length = 500)
    private String bannerUrl;

    @Column(name = "period",nullable = false, length = 10)
    private String period; // DAILY, WEEKLY

    @Column(name = "target_json", nullable = false, columnDefinition = "nvarchar(max)")
    private String targetJson;

    @Column(name = "reward_chip", nullable = false)
    private Long rewardChip;

    @Column(name = "is_active", nullable = false)
    @ColumnDefault("1")
    private Boolean isActive;
}