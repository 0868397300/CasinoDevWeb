package sopvn.demo.game.service;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import sopvn.demo.game.dto.GameActiveOptionDto;
import sopvn.demo.game.entity.GameEntity;
import sopvn.demo.game.entity.GameProviderEntity;
import sopvn.demo.game.entity.GameTypeEntity;
import sopvn.demo.game.repository.GameAdminRepository;

@Service
public class GameService {
	@Autowired
	private GameAdminRepository gameARepo;

	// Paging
	public Page<GameEntity> getPaging(int page, int size) {
		try {
			if (page < 0) {
				page = 0;
			} else if (size <= 0) {
				size = 10;
			}
			return gameARepo.findAllPaging(PageRequest.of(page, size));
		} catch (Exception e) {
			e.printStackTrace();
			return Page.empty();
		}
	}

	public Page<GameEntity> getPagingByTag(Long tagId, int page, int size) {
		try {
			if (page < 0) page = 0;
			if (size <= 0) size = 10;
			if (tagId == null || tagId <= 0) return getPaging(page, size);
			return gameARepo.findAllPagingByTag(tagId, PageRequest.of(page, size));
		} catch (Exception e) {
			e.printStackTrace();
			return Page.empty();
		}
	}

	// Get game by provider id
	public Page<GameEntity> getPagingByProviderId(long providerId, int page, int size) {
		try {
			if (page < 0) {
				page = 0;
			} else if (size <= 0) {
				size = 10;
			}
			return gameARepo.findByProviderIdPaging(providerId, PageRequest.of(page, size));
		} catch (Exception e) {
			e.printStackTrace();
			return Page.empty();
		}
	}

	// Get game by category id
	public Page<GameEntity> getPagingByCategoryId(long cateId, int page, int size) {
		try {
			if (page < 0) {
				page = 0;
			} else if (size <= 0) {
				size = 10;
			}
			return gameARepo.findByCategoryIdPaging(cateId, PageRequest.of(page, size));
		} catch (Exception e) {
			e.printStackTrace();
			return Page.empty();
		}
	}

	public GameEntity getGameById(long id) {
		try {
			return gameARepo.findById(id).orElse(null);
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}

	// add
	public int addGame(GameEntity item) {
		try {
			String code = item.getCode().trim().replaceAll("\\s+", " ");
			String name = item.getName().trim().replaceAll("\\s+", " ");
			item.setCode(code);
			item.setName(name);
			item.setCreatedAt(LocalDateTime.now());
			item.setUpdatedAt(LocalDateTime.now());
			if (gameARepo.existsCodeIgnoreSpace(code)) {
				return 3;
			} else if (gameARepo.existsNameIgnoreSpace(name)) {
				return 4;
			}
			gameARepo.save(item);
			return 1;
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
	}

	// update
	public int update(GameEntity item) {
		try {
			String code = item.getCode().trim().replaceAll("\\s+", " ");
			String name = item.getName().trim().replaceAll("\\s+", " ");
			item.setCode(code);
			item.setName(name);
			item.setUpdatedAt(LocalDateTime.now());
			if (!gameARepo.existsById(item.getId())) {
				return 0;
			} else if (gameARepo.existsCodeIgnoreSpaceAndIdNot(code, item.getId())) {
				return 3;
			} else if (gameARepo.existsNameIgnoreSpaceAndIdNot(name, item.getId())) {
				return 4;
			}
			gameARepo.save(item);
			return 1;
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
	}

	// delete
	public int delete(long id) {
		try {
			if (!gameARepo.existsById(id)) {
				return 0;
			}
			gameARepo.deleteById(id);
			return 1;
		} catch (DataIntegrityViolationException e) {
			return 2;
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
	}
	public boolean checkGameExistInGameRule(long id) {
		try {
			return gameARepo.existsRuleSetByGameId(id);
		} catch (Exception e) {
			e.printStackTrace();
			return false;
		}
	}
	//get active game 
	public List<GameActiveOptionDto> getActiveGames(){
		try {
			return gameARepo.findActiveGameOpstions();
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}
}
