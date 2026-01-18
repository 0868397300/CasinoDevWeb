package sopvn.demo.client.dto;

import java.util.List;

public class NavCategoryDto {
    private CategoryDto category;
    private List<ProviderLobbyDto> lobbies;

    public CategoryDto getCategory() { return category; }
    public void setCategory(CategoryDto category) { this.category = category; }

    public List<ProviderLobbyDto> getLobbies() { return lobbies; }
    public void setLobbies(List<ProviderLobbyDto> lobbies) { this.lobbies = lobbies; }
}
