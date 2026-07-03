package sopvn.demo.game.service;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import sopvn.demo.game.entity.GameAssetEntity;
import sopvn.demo.game.repository.GameAssetRepository;

@Service
public class GameAssetService {
	@Autowired
	private GameAssetRepository gameAssetRepository;

	public Page<GameAssetEntity> getPagingByGameId(long gameId, int page, int size) {
		try {
			if (page < 0) {
				page = 0;
			} else if (size <= 0) {
				size = 10;
			}
			return gameAssetRepository.findByGameIdPaging(gameId, PageRequest.of(page, size));
		} catch (Exception e) {
			e.printStackTrace();
			return Page.empty();
		}
	}

	public int addGameAsset(GameAssetEntity item) {
		try {
			if(gameAssetRepository.existsByGameIdAndSortOrder(item.getGame().getId(), item.getSortOrder())) {
				return 2;
			}
			gameAssetRepository.save(item);
			return 1;
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
	}

	public int delete(long id) {
		try {
			if (!gameAssetRepository.existsById(id)) {
				return -1;
			}
			gameAssetRepository.deleteById(id);
			return 1;
		} catch (DataIntegrityViolationException e) {
			return 2;
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
	}

	public int update(GameAssetEntity item) {
		try {
			if(gameAssetRepository.existsDuplicateSortOrder(item.getGame().getId(), item.getSortOrder(), item.getId())) {
				return 2;
			}
			gameAssetRepository.save(item);
			return 1;
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
	}

	public GameAssetEntity getById(long id) {
		try {
			return gameAssetRepository.findById(id).orElse(null);
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}
}
