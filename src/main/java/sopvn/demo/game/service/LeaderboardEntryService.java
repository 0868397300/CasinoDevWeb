package sopvn.demo.game.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import sopvn.demo.core.entity.UserEntity;
import sopvn.demo.game.entity.GameTypeEntity;
import sopvn.demo.game.entity.LeaderboardEntryEntity;
import sopvn.demo.game.repository.LeaderBoardEntryRepository;

@Service
public class LeaderboardEntryService {
	@Autowired
	private LeaderBoardEntryRepository leaderboardEntryRepo;
	@Autowired 
	// Paging
	public Page<LeaderboardEntryEntity> getPaging(long leaderboardId,int page, int size) {
		try {
			if (page < 0)
				page = 0;
			if (size <= 0)
				size = 10;
			return leaderboardEntryRepo.findAllPaging(leaderboardId, PageRequest.of(page, size));
		} catch (Exception e) {
			e.printStackTrace();
			return Page.empty();
		}
	}	
	
}
