package sopvn.demo.game.service;

import java.util.Collections;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import sopvn.demo.game.entity.JackpotPoolEntity;
import sopvn.demo.game.repository.JackpotPoolRepository;

@Service
public class JackpotPoolService {
	@Autowired
	private JackpotPoolRepository jackpotPoolRepository;

	public List<JackpotPoolEntity> getAllByGameId(long gameId) {
		try {
			return jackpotPoolRepository.findAllByGameId(gameId);
		} catch (Exception e) {
			e.printStackTrace();
	        return Collections.emptyList();
		}
	}
}
