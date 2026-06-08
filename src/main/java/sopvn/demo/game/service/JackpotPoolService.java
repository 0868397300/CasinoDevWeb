package sopvn.demo.game.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import sopvn.demo.game.entity.JackpotPoolEntity;
import sopvn.demo.game.repository.JackpotPoolRepository;
@Service
public class JackpotPoolService {
	@Autowired
	private JackpotPoolRepository jackpotPoolRepository;
	public Page<JackpotPoolEntity> getPaging(long gameId, int page, int size){
		try {
			if(page < 0) {
				page = 0;
			}else if(size <= 0) {
				size = 10;
			}
			return jackpotPoolRepository.findAllPaging(gameId, PageRequest.of(page, size));
		} catch (Exception e) {
			e.printStackTrace();
			return Page.empty();
		}
	}
}
