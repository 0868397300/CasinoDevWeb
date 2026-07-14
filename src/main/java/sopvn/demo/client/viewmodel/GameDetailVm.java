package sopvn.demo.client.viewmodel;

import java.util.List;

public class GameDetailVm {
    private Long id;
    private String code;
    private String name;
    private String categoryCode;
    private String categoryName;
    private String categoryIconUrl;
    private String categoryBannerUrl;
    private String providerCode;
    private String providerName;
    private String providerLogoUrl;
    private String providerBannerUrl;
    private Long minBet;
    private Long maxBet;
    private String thumbnailUrl;
    private String bannerUrl;
    private Boolean hasDemo;
    private String status;
    private Boolean isFavorited;
    private List<FavoriteGameVm> relatedGames;
    private List<String> screenshots;

    // Getters and Setters
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getCategoryCode() {
        return categoryCode;
    }

    public void setCategoryCode(String categoryCode) {
        this.categoryCode = categoryCode;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public void setCategoryName(String categoryName) {
        this.categoryName = categoryName;
    }

    public String getCategoryIconUrl() {
        return categoryIconUrl;
    }

    public void setCategoryIconUrl(String categoryIconUrl) {
        this.categoryIconUrl = categoryIconUrl;
    }

    public String getCategoryBannerUrl() {
        return categoryBannerUrl;
    }

    public void setCategoryBannerUrl(String categoryBannerUrl) {
        this.categoryBannerUrl = categoryBannerUrl;
    }

    public String getProviderCode() {
        return providerCode;
    }

    public void setProviderCode(String providerCode) {
        this.providerCode = providerCode;
    }

    public String getProviderName() {
        return providerName;
    }

    public void setProviderName(String providerName) {
        this.providerName = providerName;
    }

    public String getProviderLogoUrl() {
        return providerLogoUrl;
    }

    public void setProviderLogoUrl(String providerLogoUrl) {
        this.providerLogoUrl = providerLogoUrl;
    }

    public String getProviderBannerUrl() {
        return providerBannerUrl;
    }

    public void setProviderBannerUrl(String providerBannerUrl) {
        this.providerBannerUrl = providerBannerUrl;
    }

    public Long getMinBet() {
        return minBet;
    }

    public void setMinBet(Long minBet) {
        this.minBet = minBet;
    }

    public Long getMaxBet() {
        return maxBet;
    }

    public void setMaxBet(Long maxBet) {
        this.maxBet = maxBet;
    }

    public String getThumbnailUrl() {
        return thumbnailUrl;
    }

    public void setThumbnailUrl(String thumbnailUrl) {
        this.thumbnailUrl = thumbnailUrl;
    }

    public String getBannerUrl() {
        return bannerUrl;
    }

    public void setBannerUrl(String bannerUrl) {
        this.bannerUrl = bannerUrl;
    }

    public Boolean getHasDemo() {
        return hasDemo;
    }

    public void setHasDemo(Boolean hasDemo) {
        this.hasDemo = hasDemo;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Boolean getIsFavorited() {
        return isFavorited;
    }

    public void setIsFavorited(Boolean isFavorited) {
        this.isFavorited = isFavorited;
    }

    public List<FavoriteGameVm> getRelatedGames() {
        return relatedGames;
    }

    public void setRelatedGames(List<FavoriteGameVm> relatedGames) {
        this.relatedGames = relatedGames;
    }

    public List<String> getScreenshots() {
        return screenshots;
    }

    public void setScreenshots(List<String> screenshots) {
        this.screenshots = screenshots;
    }

    public String getPlayUrl() {
        if (code == null || code.isBlank()) {
            return "#";
        }

        String c = code.trim().toUpperCase();

        if ("HILO_DT_01".equals(c)) {
            return "/gamedt/hilo";
        }

        if ("PLINKO_DT_01".equals(c)) {
            return "/gamedt/plinko";
        }

        if ("MINES_DT_01".equals(c)) {
            return "/gamedt/mines";
        }

        if ("JEWEL_DT_01".equals(c)) {
            return "/gamedt/jewel";
        }

        return "/games/" + code + "/play";
    }
}
