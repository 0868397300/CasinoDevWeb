package sopvn.demo.core.dto;

import java.util.List;

public class HomePageVm {
    private HomeKpiDto kpi;

    // Sum of jackpot pools (display purpose)
    private Long totalJackpot;
    // Used for header mega-menu (category -> lobbies)
    private List<NavCategoryDto> navCategories;

    // Main home sections (category -> lobbies + featured games)
    private List<CategorySectionDto> sections;
    private List<CategoryDto> categories;
    private List<GameCardDto> hotGames;
    private List<GameCardDto> newGames;
    private List<GameCardDto> recentGames;
    private List<GameCardDto> tagGames;
    private List<GameTagFilterDto> gameTags;
    private List<JackpotDto> jackpots;
    private List<PromotionDto> promotions;

    public HomeKpiDto getKpi() { return kpi; }
    public void setKpi(HomeKpiDto kpi) { this.kpi = kpi; }

    public Long getTotalJackpot() { return totalJackpot; }
    public void setTotalJackpot(Long totalJackpot) { this.totalJackpot = totalJackpot; }

    public List<NavCategoryDto> getNavCategories() { return navCategories; }
    public void setNavCategories(List<NavCategoryDto> navCategories) { this.navCategories = navCategories; }

    public List<CategorySectionDto> getSections() { return sections; }
    public void setSections(List<CategorySectionDto> sections) { this.sections = sections; }

    public List<CategoryDto> getCategories() { return categories; }
    public void setCategories(List<CategoryDto> categories) { this.categories = categories; }

    public List<GameCardDto> getHotGames() { return hotGames; }
    public void setHotGames(List<GameCardDto> hotGames) { this.hotGames = hotGames; }

    public List<GameCardDto> getRecentGames() { return recentGames; }
    public void setRecentGames(List<GameCardDto> recentGames) { this.recentGames = recentGames; }

    public List<GameCardDto> getNewGames() { return newGames; }
    public void setNewGames(List<GameCardDto> newGames) { this.newGames = newGames; }

    public List<GameCardDto> getTagGames() { return tagGames; }
    public void setTagGames(List<GameCardDto> tagGames) { this.tagGames = tagGames; }

    public List<GameTagFilterDto> getGameTags() { return gameTags; }
    public void setGameTags(List<GameTagFilterDto> gameTags) { this.gameTags = gameTags; }

    public List<JackpotDto> getJackpots() { return jackpots; }
    public void setJackpots(List<JackpotDto> jackpots) { this.jackpots = jackpots; }

    public List<PromotionDto> getPromotions() { return promotions; }
    public void setPromotions(List<PromotionDto> promotions) { this.promotions = promotions; }
}
