package sopvn.demo.game.dto;

/**
 * Demo context used when the project has not implemented authentication yet.
 * This stores a per-session user id and the current CHIP balance.
 */
public record DemoContext(long userId, long walletId, long chipBalance) {}
