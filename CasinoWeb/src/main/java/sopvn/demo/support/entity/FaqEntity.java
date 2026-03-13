package sopvn.demo.support.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.ColumnDefault;

@Entity
@Table(name = "faqs", schema = "support")
@Data
public class FaqEntity {

    public FaqEntity() {
		super();
		// TODO Auto-generated constructor stub
	}

	public FaqEntity(Long id, String category, String question, String answer, Boolean isActive, Integer displayOrder) {
		super();
		this.id = id;
		this.category = category;
		this.question = question;
		this.answer = answer;
		this.isActive = isActive;
		this.displayOrder = displayOrder;
	}

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public String getCategory() {
		return category;
	}

	public void setCategory(String category) {
		this.category = category;
	}

	public String getQuestion() {
		return question;
	}

	public void setQuestion(String question) {
		this.question = question;
	}

	public String getAnswer() {
		return answer;
	}

	public void setAnswer(String answer) {
		this.answer = answer;
	}

	public Boolean getIsActive() {
		return isActive;
	}

	public void setIsActive(Boolean isActive) {
		this.isActive = isActive;
	}

	public Integer getDisplayOrder() {
		return displayOrder;
	}

	public void setDisplayOrder(Integer displayOrder) {
		this.displayOrder = displayOrder;
	}

	@Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "category",nullable = false, length = 50)
    private String category;

    @Column(name = "question",nullable = false, length = 400)
    private String question;

    @Column(name = "answer",nullable = false, columnDefinition = "nvarchar(max)")
    private String answer;

    @Column(name = "is_active", nullable = false)
    @ColumnDefault("1")
    private Boolean isActive;

    @Column(name = "display_order", nullable = false)
    @ColumnDefault("0")
    private Integer displayOrder;
}