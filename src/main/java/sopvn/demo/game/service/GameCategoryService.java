package sopvn.demo.game.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import sopvn.demo.game.entity.GameCategoryEntity;
import sopvn.demo.game.repository.GameCategoryRepository;

@Service
public class GameCategoryService {
	@Autowired
	private GameCategoryRepository gameCategoryRepository;
	//Paging
	public Page<GameCategoryEntity> getPaging(int page, int size){
		try {
			if(page < 0) {
				page = 0;
			}
			if(size <= 0) {
				size = 10;
			}
			return gameCategoryRepository.findAllPaging(PageRequest.of(page, size));
		} catch (Exception e) {
			e.printStackTrace();
			return Page.empty();
		}
	}
}
