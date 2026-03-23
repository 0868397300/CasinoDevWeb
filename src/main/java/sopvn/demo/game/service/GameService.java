package sopvn.demo.game.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import sopvn.demo.game.entity.GameEntity;
import sopvn.demo.game.entity.GameTypeEntity;
import sopvn.demo.game.repository.GameAdminRepository;

@Service
public class GameService {
	@Autowired
	private GameAdminRepository gameARepo;
	//Paging
	public Page<GameEntity> getPaging(int page, int size){
		try {
			if(page < 0) {
				page = 0;
			}if(size <= 0) {
				size = 10;
			}
			return gameARepo.findAllPaging(PageRequest.of(page, size));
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
	
}
