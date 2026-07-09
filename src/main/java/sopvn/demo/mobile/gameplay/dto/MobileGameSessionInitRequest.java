package sopvn.demo.mobile.gameplay.dto;

public record MobileGameSessionInitRequest(
        Long gameId,
        String gameCode,
        Long roomId,
        String roomCode,
        String mode,
        String displayMode
) {
    public String normalizedMode() {
        String value = mode == null ? "CHIP" : mode.trim().toUpperCase();
        return value.isBlank() ? "CHIP" : value;
    }

    public String normalizedDisplayMode() {
        String value = displayMode == null ? "NATIVE" : displayMode.trim().toUpperCase();
        return value.isBlank() ? "NATIVE" : value;
    }

    public String normalizedGameCode() {
        return gameCode == null ? null : gameCode.trim();
    }

    public String normalizedRoomCode() {
        return roomCode == null ? null : roomCode.trim();
    }
}