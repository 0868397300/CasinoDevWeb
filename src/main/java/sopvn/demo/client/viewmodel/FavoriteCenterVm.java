package sopvn.demo.client.viewmodel;

import java.util.ArrayList;
import java.util.List;

public class FavoriteCenterVm {
    private List<FavoriteGameVm> games = new ArrayList<>();
    private long total;

    public List<FavoriteGameVm> getGames() {
        return games;
    }

    public void setGames(List<FavoriteGameVm> games) {
        this.games = games == null ? new ArrayList<>() : games;
        this.total = this.games.size();
    }

    public long getTotal() {
        return total;
    }

    public void setTotal(long total) {
        this.total = total;
    }

    public boolean isEmpty() {
        return games == null || games.isEmpty();
    }
}