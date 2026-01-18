package sopvn.demo.client.dto;

import java.util.List;

/**
 * A home-page section for one category:
 * - Category info (name, banner/icon)
 * - Provider lobbies (aka "sảnh")
 * - Featured games for quick entry
 */
public class CategorySectionDto {
    private CategoryDto category;
    private List<ProviderLobbyDto> lobbies;
    private List<GameCardDto> games;

    /**
     * Backward-compatible alias for templates/service code that use the name "featuredGames".
     * Internally we store the list in the field "games".
     */
    public List<GameCardDto> getFeaturedGames() {
        return games;
    }

    public void setFeaturedGames(List<GameCardDto> featuredGames) {
        this.games = featuredGames;
    }

    public CategoryDto getCategory() {
        return category;
    }

    public void setCategory(CategoryDto category) {
        this.category = category;
    }

    public List<ProviderLobbyDto> getLobbies() {
        return lobbies;
    }

    public void setLobbies(List<ProviderLobbyDto> lobbies) {
        this.lobbies = lobbies;
    }

    public List<GameCardDto> getGames() {
        return games;
    }

    public void setGames(List<GameCardDto> games) {
        this.games = games;
    }
}
