package sopvn.demo.core.dto;

public class LeaderboardRowDto {
    private Long userId;
    private String username;
    private String maskedUsername;
    private Long score;
    private String scoreText;
    private Integer rank;
    private String gameCode;
    private String gameName;
    private Integer gamesCount;
    private boolean currentUser;

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getMaskedUsername() { return maskedUsername; }
    public void setMaskedUsername(String maskedUsername) { this.maskedUsername = maskedUsername; }

    public Long getScore() { return score; }
    public void setScore(Long score) { this.score = score; }

    public String getScoreText() { return scoreText; }
    public void setScoreText(String scoreText) { this.scoreText = scoreText; }

    public Integer getRank() { return rank; }
    public void setRank(Integer rank) { this.rank = rank; }

    public String getGameCode() { return gameCode; }
    public void setGameCode(String gameCode) { this.gameCode = gameCode; }

    public String getGameName() { return gameName; }
    public void setGameName(String gameName) { this.gameName = gameName; }

    public Integer getGamesCount() { return gamesCount; }
    public void setGamesCount(Integer gamesCount) { this.gamesCount = gamesCount; }

    public boolean isCurrentUser() { return currentUser; }
    public void setCurrentUser(boolean currentUser) { this.currentUser = currentUser; }
}
