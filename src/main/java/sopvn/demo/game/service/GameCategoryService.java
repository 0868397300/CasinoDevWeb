package sopvn.demo.game.service;

import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import sopvn.demo.game.entity.GameCategoryEntity;
import sopvn.demo.game.entity.GameTagEntity;
import sopvn.demo.game.repository.GameCategoryRepository;
import sopvn.demo.game.util.FileUtility;

@Service
public class GameCategoryService {
	@Autowired
	private GameCategoryRepository gameCategoryRepository;

	// Paging
	public Page<GameCategoryEntity> getPaging(int page, int size) {
		try {
			if (page < 0) {
				page = 0;
			}
			if (size <= 0) {
				size = 10;
			}
			return gameCategoryRepository.findAllPaging(PageRequest.of(page, size));
		} catch (Exception e) {
			e.printStackTrace();
			return Page.empty();
		}
	}
	public List<GameCategoryEntity> getActiveCate(boolean active){
		try {
			return gameCategoryRepository.findByIsActive(active);
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}
	// add
	public int add(GameCategoryEntity item) {
		try {
			String code = item.getCode().trim().replaceAll("\\s+", " ");
			String name = item.getName().trim().replaceAll("\\s+", " ");
			item.setCode(code);
			item.setName(name);
			if (gameCategoryRepository.existsCodeIgnoreSpace(code)) {
				return 3;
			} else if (gameCategoryRepository.existsNameIgnoreSpace(name)) {
				return 4;
			} else if (gameCategoryRepository.existsDisplayOrder(item.getDisplayOrder())) {
				return 5;
			}
			gameCategoryRepository.save(item);
			return 1;
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
	}

	// update
	public int update(GameCategoryEntity item) {
		try {
			String code = item.getCode().trim().replaceAll("\\s+", " ");
			String name = item.getName().trim().replaceAll("\\s+", " ");
			item.setCode(code);
			item.setName(name);
			if (!gameCategoryRepository.existsById(item.getId())) {
				return 0;
			} else if (gameCategoryRepository.existsCodeIgnoreSpaceAndIdNot(code, item.getId())) {
				return 3;
			} else if (gameCategoryRepository.existsNameIgnoreSpaceAndIdNot(name, item.getId())) {
				return 4;
			} else if (gameCategoryRepository.existsDisplayOrderAndIdNot(item.getDisplayOrder(), item.getId())) {
				return 5;
			}
			gameCategoryRepository.save(item);
			return 1;
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
	}

	public int delete(long id) {
		try {
			Optional<GameCategoryEntity> cateItem = gameCategoryRepository.findById(id);
			if (cateItem.isEmpty()) {
				return 0;
			}
			GameCategoryEntity cate = cateItem.get();
			gameCategoryRepository.deleteById(id);
			FileUtility.deleteFile("uploads/icons", cate.getIconUrl());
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
	public GameCategoryEntity getGameCategoryById(long id) {
		try {
			return gameCategoryRepository.findById(id).orElse(null);
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}

}
