package sopvn.demo.game.dto;

/**
 * Slots spin request.
 *
 * buyScatter=true means the player purchases entry into Free Spins (Scatter mode)
 * with cost = bet * 75, then performs the first Free Spin immediately.
 */
public record SlotsSpinRequest(long bet, boolean buyScatter) {
    public SlotsSpinRequest(long bet) {
        this(bet, false);
    }
}
