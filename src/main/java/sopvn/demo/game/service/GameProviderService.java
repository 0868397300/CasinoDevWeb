package sopvn.demo.game.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import sopvn.demo.game.entity.GameProviderEntity;
import sopvn.demo.game.repository.GameProviderRepository;

@Service
public class GameProviderService {
	@Autowired
	private GameProviderRepository gameProviderRepository;
	//Paging
	public Page<GameProviderEntity> getPaging(int page, int size){
		try {
			if(page < 0) {
				page = 0;
			}
			if(size <= 0) {
				size = 10;
			}
			return gameProviderRepository.findAllPaging(PageRequest.of(page, size));
		} catch (Exception e) {
			e.printStackTrace();
			return Page.empty();
		}
	}
}
