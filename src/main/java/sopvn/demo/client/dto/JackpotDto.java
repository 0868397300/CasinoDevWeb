package sopvn.demo.client.dto;

import java.time.LocalDateTime;

public class JackpotDto {
    private Long gameId;
    private String gameCode;
    private String gameName;
    private Long poolBalance;
    private LocalDateTime updatedAt;
    private String thumbnailUrl;

    public Long getGameId() { return gameId; }
    public void setGameId(Long gameId) { this.gameId = gameId; }

    public String getGameCode() { return gameCode; }
    public void setGameCode(String gameCode) { this.gameCode = gameCode; }

    public String getGameName() { return gameName; }
    public void setGameName(String gameName) { this.gameName = gameName; }

    public Long getPoolBalance() { return poolBalance; }
    public void setPoolBalance(Long poolBalance) { this.poolBalance = poolBalance; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    public String getThumbnailUrl() { return thumbnailUrl; }
    public void setThumbnailUrl(String thumbnailUrl) { this.thumbnailUrl = thumbnailUrl; }
}
