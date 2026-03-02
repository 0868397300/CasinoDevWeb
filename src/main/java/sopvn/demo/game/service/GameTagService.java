package sopvn.demo.game.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import sopvn.demo.game.entity.GameTagEntity;
import sopvn.demo.game.repository.GameTagRepository;

@Service
public class GameTagService {
	@Autowired
	private GameTagRepository gameTagRepo;

	// Paging
	public Page<GameTagEntity> getPaging(int page, int size) {
		try {
			if (page < 0)
				page = 0;
			if (size <= 0)
				size = 10;
			return gameTagRepo.findAllPaging(PageRequest.of(page, size));
		} catch (Exception e) {
			e.printStackTrace();
			return Page.empty();
		}
	}

	// Add
	public int add(GameTagEntity item) {
		try {
			if (gameTagRepo.existsByCodeIgnoreCase(item.getCode())) {
				return 3;
			}
			if (gameTagRepo.existsByNameIgnoreCase(item.getName())) {
				return 3;
			}
			gameTagRepo.save(item);
			return 1;
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
	}

	// Update
	public int update(GameTagEntity item) {
		try {
			if(!gameTagRepo.existsById(item.getId())) {
				return 0;
			};
			gameTagRepo.save(item);
			return 1;
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
	}

	// Delete
	public int delete(long id) {
		try {
			if (!gameTagRepo.existsById(id)) {
				return 0;
			}
			gameTagRepo.deleteById(id);
			return 1;
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
	}

	//GetById
	public GameTagEntity getGameTagById(long id) {
	    try {
	        return gameTagRepo.findById(id).orElse(null);
	    } catch (Exception e) {
	        e.printStackTrace();
	        return null;
	    }
	}
}
