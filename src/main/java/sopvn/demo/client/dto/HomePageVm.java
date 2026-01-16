package sopvn.demo.client.dto;

import java.util.List;

public class HomePageVm {
    private HomeKpiDto kpi;
    private List<CategoryDto> categories;
    private List<GameCardDto> hotGames;
    private List<GameCardDto> newGames;
    private List<JackpotDto> jackpots;

    public HomeKpiDto getKpi() { return kpi; }
    public void setKpi(HomeKpiDto kpi) { this.kpi = kpi; }

    public List<CategoryDto> getCategories() { return categories; }
    public void setCategories(List<CategoryDto> categories) { this.categories = categories; }

    public List<GameCardDto> getHotGames() { return hotGames; }
    public void setHotGames(List<GameCardDto> hotGames) { this.hotGames = hotGames; }

    public List<GameCardDto> getNewGames() { return newGames; }
    public void setNewGames(List<GameCardDto> newGames) { this.newGames = newGames; }

    public List<JackpotDto> getJackpots() { return jackpots; }
    public void setJackpots(List<JackpotDto> jackpots) { this.jackpots = jackpots; }
}
