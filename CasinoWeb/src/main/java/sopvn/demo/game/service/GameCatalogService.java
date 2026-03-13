package sopvn.demo.game.service;

import org.springframework.stereotype.Service;
import sopvn.demo.game.dto.GameInfo;
import sopvn.demo.game.repository.GameJdbcRepository;

@Service
public class GameCatalogService {

    private final GameJdbcRepository repo;

    public GameCatalogService(GameJdbcRepository repo) {
        this.repo = repo;
    }

    public GameInfo findByCode(String code) {
        return repo.findGameByCode(code);
    }
}
