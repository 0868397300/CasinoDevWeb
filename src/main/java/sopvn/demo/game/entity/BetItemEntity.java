package sopvn.demo.game.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.ColumnDefault;
import java.math.BigDecimal;

@Entity
@Table(name = "bet_items", schema = "game")
@Data
public class BetItemEntity {

    public BetItemEntity() {
		super();
		// TODO Auto-generated constructor stub
	}

	public BetItemEntity(Long id, BetEntity bet, String betTypeCode, String selectionCode, Long stake, BigDecimal odds,
			Long payout, String resultStatus) {
		super();
		this.id = id;
		this.bet = bet;
		this.betTypeCode = betTypeCode;
		this.selectionCode = selectionCode;
		this.stake = stake;
		this.odds = odds;
		this.payout = payout;
		this.resultStatus = resultStatus;
	}

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public BetEntity getBet() {
		return bet;
	}

	public void setBet(BetEntity bet) {
		this.bet = bet;
	}

	public String getBetTypeCode() {
		return betTypeCode;
	}

	public void setBetTypeCode(String betTypeCode) {
		this.betTypeCode = betTypeCode;
	}

	public String getSelectionCode() {
		return selectionCode;
	}

	public void setSelectionCode(String selectionCode) {
		this.selectionCode = selectionCode;
	}

	public Long getStake() {
		return stake;
	}

	public void setStake(Long stake) {
		this.stake = stake;
	}

	public BigDecimal getOdds() {
		return odds;
	}

	public void setOdds(BigDecimal odds) {
		this.odds = odds;
	}

	public Long getPayout() {
		return payout;
	}

	public void setPayout(Long payout) {
		this.payout = payout;
	}

	public String getResultStatus() {
		return resultStatus;
	}

	public void setResultStatus(String resultStatus) {
		this.resultStatus = resultStatus;
	}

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