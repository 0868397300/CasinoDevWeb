package sopvn.demo.game.dto.qc;

/**
 * Client-side Quyết chiến settle request.
 *
 * NOTE: The spin logic is executed on the client for visual parity.
 * The server only performs wallet ledger + bet/round audit.
 */
public record QcSettleRequest(
        long bet,
        long totalWin,
        boolean inFreeSpins,
        boolean buyFeature,
        String clientSpinId
) {}
