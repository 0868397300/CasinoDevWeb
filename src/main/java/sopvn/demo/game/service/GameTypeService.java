package sopvn.demo.game.service;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import sopvn.demo.game.entity.GameTagEntity;
import sopvn.demo.game.entity.GameTypeEntity;
import sopvn.demo.game.repository.GameTypeRepository;

@Service
public class GameTypeService {
	@Autowired
	private GameTypeRepository gameTypeRepository;

	// Paging
	public Page<GameTypeEntity> getPaging(int page, int size) {
		try {
			if (page < 0) {
				page = 0;
			}
			else if (size <= 0) {
				size = 10;
			}
			return gameTypeRepository.findAllPaging(PageRequest.of(page, size));
		} catch (Exception e) {
			e.printStackTrace();
			return Page.empty();
		}
	}

	public List<GameTypeEntity> getActiveGameType(boolean active){
		try {
			return gameTypeRepository.findByIsActive(active);
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}
	// add
	public int add(GameTypeEntity item) {
		try {
			String code = item.getCode().trim().replaceAll("\\s+", " ");
			String name = item.getName().trim().replaceAll("\\s+", " ");
			item.setCode(code);
			item.setName(name);
			if (gameTypeRepository.existsCodeIgnoreSpace(code)) {
				return 3;
			}
			;
			if (gameTypeRepository.existsNameIgnoreSpace(name)) {
				return 4;
			}
			gameTypeRepository.save(item);
			return 1;
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
	}

	// update
	public int update(GameTypeEntity item) {
		try {
			String code = item.getCode().trim().replaceAll("\\s+", " ");
			String name = item.getName().trim().replaceAll("\\s+", " ");
			if (!gameTypeRepository.existsById(item.getId())) {
				return 0;
			}
			if (gameTypeRepository.existsCodeIgnoreSpaceAndIdNot(code, item.getId())) {
				return 3;
			}
			if (gameTypeRepository.existsNameIgnoreSpaceAndIdNot(name, item.getId())) {
				return 4;
			}
			gameTypeRepository.save(item);
			return 1;
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
	}

	public int delete(long id) {
		try {
			if (!gameTypeRepository.existsById(id)) {
				return 0;
			}
			gameTypeRepository.deleteById(id);
			return 1;
		}catch(DataIntegrityViolationException e){
			return 2;
		}
		catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
	}

	// GetById
	public GameTypeEntity getGameTypeById(long id) {
		try {
			return gameTypeRepository.findById(id).orElse(null);
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}
}
