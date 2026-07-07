package sopvn.demo.client.viewmodel;

import java.time.LocalDateTime;

public class FavoriteGameVm {
    private Long id;
    private String code;
    private String name;
    private String categoryCode;
    private String categoryName;
    private String providerCode;
    private String providerName;
    private Long minBet;
    private Long maxBet;
    private String thumbnailUrl;
    private String bannerUrl;
    private Boolean hasDemo;
    private String status;
    private LocalDateTime favoritedAt;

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

    public LocalDateTime getFavoritedAt() {
        return favoritedAt;
    }

    public void setFavoritedAt(LocalDateTime favoritedAt) {
        this.favoritedAt = favoritedAt;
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

        return "/games/" + code + "/play";
    }
}