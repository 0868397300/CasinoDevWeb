package sopvn.demo.core.dto;

public class LeaderboardGameDto {
    private Long gameId;
    private String gameCode;
    private String gameName;

    public LeaderboardGameDto() {}

    public LeaderboardGameDto(Long gameId, String gameCode, String gameName) {
        this.gameId = gameId;
        this.gameCode = gameCode;
        this.gameName = gameName;
    }

    public Long getGameId() { return gameId; }
    public void setGameId(Long gameId) { this.gameId = gameId; }

    public String getGameCode() { return gameCode; }
    public void setGameCode(String gameCode) { this.gameCode = gameCode; }

    public String getGameName() { return gameName; }
    public void setGameName(String gameName) { this.gameName = gameName; }
}
