package sopvn.demo.game.service;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import sopvn.demo.game.entity.GameProviderEntity;
import sopvn.demo.game.entity.JackpotPoolEntity;
import sopvn.demo.game.repository.GameProviderRepository;
import sopvn.demo.game.util.FileUtility;

@Service
public class GameProviderService {
	@Autowired
	private GameProviderRepository gameProviderRepository;

	// Paging
	public Page<GameProviderEntity> getPaging(long cateId, int page, int size) {
		try {
			if (page < 0) {
				page = 0;
			}
			if (size <= 0) {
				size = 10;
			}
			return gameProviderRepository.findByCategoryIdPaging(cateId, PageRequest.of(page, size));
		} catch (Exception e) {
			e.printStackTrace();
			return Page.empty();
		}
	}
	public List<GameProviderEntity> getActiveProvider(boolean active){
		try {
			return gameProviderRepository.findByIsActive(active);
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}
	public List<GameProviderEntity> getAllByCateId(long cateId) {
		try {
			return gameProviderRepository.findAllByCateId(cateId);
		} catch (Exception e) {
			e.printStackTrace();
	        return Collections.emptyList();
		}
	}
	// add
	public int add(GameProviderEntity item) {
		try {
			String code = item.getCode().trim().replaceAll("\\s+", " ");
			String name = item.getName().trim().replaceAll("\\s+", " ");
			item.setCode(code);
			item.setName(name);
			if (gameProviderRepository.existsCodeIgnoreSpace(code)) {
				return 3;
			} else if (gameProviderRepository.existsNameIgnoreSpace(name)) {
				return 4;
			} 
			gameProviderRepository.save(item);
			return 1;
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
	}

	// update
	public int update(GameProviderEntity item) {
		try {
			String code = item.getCode().trim().replaceAll("\\s+", " ");
			String name = item.getName().trim().replaceAll("\\s+", " ");
			item.setCode(code);
			item.setName(name);
			if (!gameProviderRepository.existsById(item.getId())) {
				return 0;
			} else if (gameProviderRepository.existsCodeIgnoreSpaceAndIdNot(code, item.getId())) {
				return 3;
			} else if (gameProviderRepository.existsNameIgnoreSpaceAndIdNot(name, item.getId())) {
				return 4;
			}
			gameProviderRepository.save(item);
			return 1;
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
	}

	public int delete(long id) {
		try {
			Optional<GameProviderEntity> providerItem = gameProviderRepository.findById(id);
			if (providerItem.isEmpty()) {
				return 0;
			}
			GameProviderEntity cate = providerItem.get();
			gameProviderRepository.deleteById(id);
			FileUtility.deleteFile("uploads/logos", cate.getLogoUrl());
			FileUtility.deleteFile("uploads/banners", cate.getBannerUrl());
			return 1;
		} catch (DataIntegrityViolationException e) {
			return 2;
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
	}

	// GetById
	public GameProviderEntity getGameProviderById(long id) {
		try {
			return gameProviderRepository.findById(id).orElse(null);
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}
}
