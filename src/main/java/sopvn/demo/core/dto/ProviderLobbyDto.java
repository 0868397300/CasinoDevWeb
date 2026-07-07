package sopvn.demo.core.dto;

public class ProviderLobbyDto {
    private Long id;
    private String code;
    private String name;
    private String logoUrl;
    private String bannerUrl;
    private Long gameCount;
    private String gamesJson;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getLogoUrl() { return logoUrl; }
    public void setLogoUrl(String logoUrl) { this.logoUrl = logoUrl; }

    public String getBannerUrl() { return bannerUrl; }
    public void setBannerUrl(String bannerUrl) { this.bannerUrl = bannerUrl; }

    public Long getGameCount() { return gameCount; }
    public void setGameCount(Long gameCount) { this.gameCount = gameCount; }

    public String getGamesJson() { return gamesJson; }
    public void setGamesJson(String gamesJson) { this.gamesJson = gamesJson; }
}
