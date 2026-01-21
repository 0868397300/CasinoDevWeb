package sopvn.demo.game.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.ColumnDefault;
import java.math.BigDecimal;

@Entity
@Table(name = "bet_items", schema = "game")
@Data
public class BetItemEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "bet_id", nullable = false)
    @ToString.Exclude // Tránh vòng lặp vô tận khi in log
    private BetEntity bet;

    @Column(name = "bet_type_code", nullable = false, length = 30)
    private String betTypeCode; // Ví dụ: PLAYER, BANKER, TIE

    @Column(name = "selection_code", nullable = false, length = 50)
    private String selectionCode;

    @Column(name = "stake",nullable = false)
    private Long stake; // Tiền đặt cho cửa này

    // Odds trong SQL là decimal(18,6)
    @Column(name = "odds",nullable = false, precision = 18, scale = 6)
    private BigDecimal odds;

    @Column(name = "payout",nullable = false)
    @ColumnDefault("0")
    private Long payout;

    @Column(name = "result_status", nullable = false, length = 10)
    @ColumnDefault("'LOSE'")
    private String resultStatus; // WIN, LOSE
}