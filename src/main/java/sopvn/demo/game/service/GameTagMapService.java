package sopvn.demo.game.service;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import jakarta.transaction.Transactional;
import sopvn.demo.game.entity.GameEntity;
import sopvn.demo.game.entity.GameTagEntity;
import sopvn.demo.game.entity.GameTagMapEntity;
import sopvn.demo.game.repository.GameAdminRepository;
import sopvn.demo.game.repository.GameTagMapRepository;
import sopvn.demo.game.repository.GameTagRepository;
@Service
public class GameTagMapService {
	@Autowired
	private GameTagMapRepository gameTagMapRepo;
	@Autowired 
	private GameAdminRepository gameARepo;
	@Autowired
	private GameTagRepository gameTagRepo;
	public Page<GameTagMapEntity> findAllPaging(long gameId, int page, int size){
		try {
			if(page < 0) {
				page = 0;
			}
			if(size <= 0) {
				size = 10;
			}
			return gameTagMapRepo.findGameTagMap(gameId, PageRequest.of(page, size));
		} catch (Exception e) {
			e.printStackTrace();
			return Page.empty();
		}
	}
	// add
	public int addGameTagMap(long gameId, long tagId) {
		try {
			if(gameTagMapRepo.existsByGame_IdAndGameTag_Id(gameId, tagId)) {
				return 2;
			}
			GameEntity game = gameARepo.findById(gameId).orElse(null);
			GameTagEntity tag = gameTagRepo.findById(tagId).orElse(null);
			if(game == null || tag == null) {
				return 0;
			}
			GameTagMapEntity item = new GameTagMapEntity();
			GameTagMapEntity.GameTagMapId id = new GameTagMapEntity.GameTagMapId(gameId, tagId);
			item.setId(id);
			item.setGame(game);
			item.setGameTag(tag);
	        gameTagMapRepo.save(item);
			return 1;
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
	}
	// delete đúng 1 tag của đúng 1 game
	@Transactional
	public int delete(long gameId, long tagId) {
		try {
			GameTagMapEntity.GameTagMapId id = new GameTagMapEntity.GameTagMapId(gameId, tagId);
			if (!gameTagMapRepo.existsById(id)) {
				return 0;
			}
			gameTagMapRepo.deleteById(id);
			return 1;
		} catch (DataIntegrityViolationException e) {
			return 2;
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
	}

}
