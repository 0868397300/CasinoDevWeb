package sopvn.demo.game.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import sopvn.demo.game.entity.GameAssetEntity;
import sopvn.demo.game.repository.GameAssetRepository;

@Service
public class GameAssetService {
	@Autowired
	private GameAssetRepository gameAssetRepository;

	@Autowired
	private JdbcTemplate jdbc;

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
			if (gameAssetRepository.existsByGameIdAndSortOrder(item.getGame().getId(), item.getSortOrder())) {
				return 2;
			}
			GameAssetEntity saved = gameAssetRepository.save(item);
			syncGameCoverImages(saved.getGame().getId());
			return 1;
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
	}

	public int delete(long id) {
		Long gameId = null;
		try {
			GameAssetEntity existing = gameAssetRepository.findById(id).orElse(null);
			if (existing == null) {
				return -1;
			}
			if (existing.getGame() != null) {
				gameId = existing.getGame().getId();
			}
			gameAssetRepository.deleteById(id);
			if (gameId != null) {
				syncGameCoverImages(gameId);
			}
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
			if (gameAssetRepository.existsDuplicateSortOrder(item.getGame().getId(), item.getSortOrder(), item.getId())) {
				return 2;
			}
			GameAssetEntity saved = gameAssetRepository.save(item);
			syncGameCoverImages(saved.getGame().getId());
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

	/**
	 * Đồng bộ ảnh đại diện game về game.games để client/admin cùng dùng một nguồn chuẩn.
	 * Nếu admin upload ảnh trong Game Asset:
	 * - THUMBNAIL đầu tiên theo sort_order sẽ đẩy vào game.games.thumbnail_url
	 * - BANNER đầu tiên theo sort_order sẽ đẩy vào game.games.banner_url
	 * Nếu xóa hết asset của loại đó thì trả về noimage.png để UI dùng fallback mặc định.
	 */
	public void syncGameCoverImages(Long gameId) {
		if (gameId == null || gameId <= 0) {
			return;
		}
		try {
			jdbc.update("""
				UPDATE g
				SET
				    thumbnail_url = COALESCE((
				        SELECT TOP 1 ga.url
				        FROM game.game_assets ga
				        WHERE ga.game_id = g.id
				          AND ga.type = N'THUMBNAIL'
				          AND NULLIF(ga.url, N'') IS NOT NULL
				          AND ga.url <> N'noimage.png'
				        ORDER BY ga.sort_order ASC, ga.id ASC
				    ), N'noimage.png'),
				    banner_url = COALESCE((
				        SELECT TOP 1 ga.url
				        FROM game.game_assets ga
				        WHERE ga.game_id = g.id
				          AND ga.type = N'BANNER'
				          AND NULLIF(ga.url, N'') IS NOT NULL
				          AND ga.url <> N'noimage.png'
				        ORDER BY ga.sort_order ASC, ga.id ASC
				    ), N'noimage.png'),
				    updated_at = SYSUTCDATETIME()
				FROM game.games g
				WHERE g.id = ?
				""", gameId);
		} catch (Exception e) {
			e.printStackTrace();
		}
	}
}
