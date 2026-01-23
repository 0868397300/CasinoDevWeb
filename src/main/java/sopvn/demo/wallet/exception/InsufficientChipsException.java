package sopvn.demo.wallet.exception;

/**
 * Thrown when user does not have enough available chip balance for a bet.
 */
public class InsufficientChipsException extends RuntimeException {

    private final long required;
    private final long available;

    public InsufficientChipsException(long required, long available) {
        super("INSUFFICIENT_CHIPS");
        this.required = required;
        this.available = available;
    }

    public long getRequired() {
        return required;
    }

    public long getAvailable() {
        return available;
    }
}
