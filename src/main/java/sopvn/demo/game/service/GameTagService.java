package sopvn.demo.game.service;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import sopvn.demo.game.entity.GameProviderEntity;
import sopvn.demo.game.entity.GameTagEntity;
import sopvn.demo.game.entity.GameTypeEntity;
import sopvn.demo.game.repository.GameTagMapRepository;
import sopvn.demo.game.repository.GameTagRepository;

@Service
public class GameTagService {
	@Autowired
	private GameTagRepository gameTagRepo;
	@Autowired
	private GameTagMapRepository gameTagMapRepo;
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

	//add
		public int add(GameTagEntity item) {
			try {
				String code = item.getCode().trim().replaceAll("\\s+", " ");
				String name = item.getName().trim().replaceAll("\\s+", " ");
				item.setCode(code);
				item.setName(name);
				if(gameTagRepo.existsCodeIgnoreSpace(code)) {
					return 3;
				};
				if(gameTagRepo.existsNameIgnoreSpace(name)) {
					return 4;
				}
				gameTagRepo.save(item);
				return 1;
			} catch (Exception e) {
				e.printStackTrace();
				return 0;
			}
		}
		//update
		public int update(GameTagEntity item) {
			try {
				String code = item.getCode().trim().replaceAll("\\s+", " ");
				String name = item.getName().trim().replaceAll("\\s+", " ");
				if(!gameTagRepo.existsById(item.getId())) {
					return 0;
				}
				if(gameTagRepo.existsCodeIgnoreSpaceAndIdNot(code, item.getId())) {
					return 3;
				}
				if(gameTagRepo.existsNameIgnoreSpaceAndIdNot(name, item.getId())) {
					return 4;
				}
				gameTagRepo.save(item);
				return 1;
			} catch (Exception e) {
				e.printStackTrace();
				return 0;
			}
		}	
		public int delete(long id) {
			try {
				if (!gameTagRepo.existsById(id)) {
					return 0;
				}
				if(gameTagMapRepo.existsByGameTag_Id(id)){
				    return 2;
				}
				gameTagRepo.deleteById(id);
				return 1;
			} catch (Exception e) {
				e.printStackTrace();
				return 0;
			}
		}
		// GetById
		public GameTagEntity getGameTagById(long id) {
			try {
				return gameTagRepo.findById(id).orElse(null);
			} catch (Exception e) {
				e.printStackTrace();
				return null;
			}
		}
		public List<GameTagEntity> getActiveTag(int active){
			try {
				return gameTagRepo.findByActive(active);
			} catch (Exception e) {
				e.printStackTrace();
				return null;
			}
		}
}
