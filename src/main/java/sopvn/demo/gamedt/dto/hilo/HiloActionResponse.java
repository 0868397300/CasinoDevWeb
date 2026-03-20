package sopvn.demo.gamedt.dto.hilo;

public record HiloActionResponse(
        boolean success,
        String message,
        HiloStateResponse state
) {
    public static HiloActionResponse ok(String message, HiloStateResponse state) {
        return new HiloActionResponse(true, message, state);
    }

    public static HiloActionResponse error(String message, HiloStateResponse state) {
        return new HiloActionResponse(false, message, state);
    }
}