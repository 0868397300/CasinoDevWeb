package sopvn.demo.promo.entity;

import jakarta.persistence.*;
import lombok.Data;

@Entity
@Table(name = "vip_tiers", schema = "promo")
@Data
public class VipTierEntity {

    public VipTierEntity() {
		super();
		// TODO Auto-generated constructor stub
	}

	public VipTierEntity(Long id, String code, String name, Long minPoints, String benefitsJson) {
		super();
		this.id = id;
		this.code = code;
		this.name = name;
		this.minPoints = minPoints;
		this.benefitsJson = benefitsJson;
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

	public Long getMinPoints() {
		return minPoints;
	}

	public void setMinPoints(Long minPoints) {
		this.minPoints = minPoints;
	}

	public String getBenefitsJson() {
		return benefitsJson;
	}

	public void setBenefitsJson(String benefitsJson) {
		this.benefitsJson = benefitsJson;
	}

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