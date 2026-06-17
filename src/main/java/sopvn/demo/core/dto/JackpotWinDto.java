package sopvn.demo.core.dto;

import java.time.LocalDateTime;

public class JackpotWinDto {
    private Long id;
    private Long userId;
    private String username;
    private String maskedUsername;
    private Long amount;
    private String amountText;
    private LocalDateTime createdAt;
    private String createdAtText;
    private Long gameId;
    private String gameCode;
    private String gameName;
    private String thumbnailUrl;
    private String launchUrl;
    private String roomName;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getMaskedUsername() { return maskedUsername; }
    public void setMaskedUsername(String maskedUsername) { this.maskedUsername = maskedUsername; }

    public Long getAmount() { return amount; }
    public void setAmount(Long amount) { this.amount = amount; }

    public String getAmountText() { return amountText; }
    public void setAmountText(String amountText) { this.amountText = amountText; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public String getCreatedAtText() { return createdAtText; }
    public void setCreatedAtText(String createdAtText) { this.createdAtText = createdAtText; }

    public Long getGameId() { return gameId; }
    public void setGameId(Long gameId) { this.gameId = gameId; }

    public String getGameCode() { return gameCode; }
    public void setGameCode(String gameCode) { this.gameCode = gameCode; }

    public String getGameName() { return gameName; }
    public void setGameName(String gameName) { this.gameName = gameName; }

    public String getThumbnailUrl() { return thumbnailUrl; }
    public void setThumbnailUrl(String thumbnailUrl) { this.thumbnailUrl = thumbnailUrl; }

    public String getLaunchUrl() { return launchUrl; }
    public void setLaunchUrl(String launchUrl) { this.launchUrl = launchUrl; }

    public String getRoomName() { return roomName; }
    public void setRoomName(String roomName) { this.roomName = roomName; }
}
