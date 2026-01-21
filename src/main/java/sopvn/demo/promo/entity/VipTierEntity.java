package sopvn.demo.promo.entity;

import jakarta.persistence.*;
import lombok.Data;

@Entity
@Table(name = "vip_tiers", schema = "promo")
@Data
public class VipTierEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "code",nullable = false, unique = true, length = 30)
    private String code;

    @Column(name = "name",nullable = false, length = 100)
    private String name;

    @Column(name = "min_points", nullable = false)
    private Long minPoints;

    @Column(name = "benefits_json", nullable = false, columnDefinition = "nvarchar(max)")
    private String benefitsJson;
}