package sopvn.demo.game.service;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import sopvn.demo.game.entity.GameTagEntity;
import sopvn.demo.game.entity.LeaderboardEntity;
import sopvn.demo.game.repository.LeaderBoardRepository;

@Service
public class LeaderBoardService {
	@Autowired
	private LeaderBoardRepository leaderBoardRepository;

//Paging
	public Page<LeaderboardEntity> getPaging(long gameId, int page, int size) {
		try {
			if (page < 0) {
				page = 0;
			}
			if (size <= 0) {
				size = 10;
			}
			return leaderBoardRepository.findTopLeaderBoard(gameId, PageRequest.of(page, size));
		} catch (Exception e) {
			e.printStackTrace();
			return Page.empty();
		}
	}

	// add
	public int add(LeaderboardEntity item) {
		try {
			Long gameId = item.getGame().getId();
			String scope = item.getScope();
			LocalDate start = item.getPeriodStart();
			LocalDate end = item.getPeriodEnd();
			if (start == null || end == null || scope == null || gameId == null) {
				return 0;
			}
			if (end.isBefore(start)) {
				return 3;
			}
			long days = ChronoUnit.DAYS.between(start, end) + 1; 
			if ("WEEKLY".equals(scope)) {
				if (days != 7) { 
					return 4;
				}
			}
			if ("MONTHLY".equals(scope)) {
				if (start.getMonth() != end.getMonth() || start.getYear() != end.getYear()) {
					return 5;
				}
				int lengthOfMonth = start.lengthOfMonth();

				if (days != lengthOfMonth) {
					return 5;
				}
			}
			boolean isOverlap = leaderBoardRepository.existsOverlap(gameId, scope, start, end);
			if (isOverlap) {
				return 2;
			}

			leaderBoardRepository.save(item);
			return 1;

		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
	}

	// update
	public int update(LeaderboardEntity item) {
	    try {
	        Long gameId = item.getGame().getId();
	        String scope = item.getScope();
	        LocalDate start = item.getPeriodStart();
	        LocalDate end = item.getPeriodEnd();
	        Long id = item.getId();

	        if (start == null || end == null || scope == null || gameId == null || id == null) {
	            return 0;
	        }

	        if (end.isBefore(start)) {
	            return 3;
	        }

	        long days = ChronoUnit.DAYS.between(start, end) + 1;
	        if ("WEEKLY".equals(scope)) {
	            if (days != 7) {
	                return 4;
	            }
	        }
	        if ("MONTHLY".equals(scope)) {
	            if (start.getMonth() != end.getMonth() || start.getYear() != end.getYear()) {
	                return 5;
	            }
	            int lengthOfMonth = start.lengthOfMonth();
	            if (days != lengthOfMonth) {
	                return 5;
	            }
	        }
	        boolean isOverlap = leaderBoardRepository.existsOverlapForUpdate(
	                gameId, scope, start, end, id
	        );
	        if (isOverlap) {
	            return 2;
	        }
	        leaderBoardRepository.save(item);
	        return 1;
	    } catch (Exception e) {
	        e.printStackTrace();
	        return 0;
	    }
	}

	public int delete(long id) {
		try {
			if (!leaderBoardRepository.existsById(id)) {
				return 0;
			}
			leaderBoardRepository.deleteById(id);
			return 1;
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
	}

	// GetById
	public LeaderboardEntity getLeaderboardById(long id) {
		try {
			return leaderBoardRepository.findById(id).orElse(null);
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}
}
