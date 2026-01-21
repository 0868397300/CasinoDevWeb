package sopvn.demo.support.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.ColumnDefault;

@Entity
@Table(name = "faqs", schema = "support")
@Data
public class FaqEntity {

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