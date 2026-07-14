package sopvn.demo.game.service;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import sopvn.demo.game.entity.GameRoomEntity;
import sopvn.demo.game.repository.GameRoomRepository;

@Service
public class GameRoomService {
	@Autowired
	private GameRoomRepository gameRoomRepository;

	public Page<GameRoomEntity> getPaging(long gameId, int page, int size) {
		try {
			if (page < 0) {
				page = 0;
			}
			if (size <= 0) {
				size = 10;
			}
			return gameRoomRepository.findGameRoomByGameIdPaging(gameId, PageRequest.of(page, size));
		} catch (Exception e) {
			e.printStackTrace();
			return Page.empty();
		}
	}

	public int AddGameRoom(GameRoomEntity item) {
		try {
			String code = item.getRoomCode().trim().replaceAll("\\s+", " ");
			String name = item.getName().trim().replaceAll("\\s+", " ");
			item.setName(name);
			item.setRoomCode(code);
			if (gameRoomRepository.existsCodeIgnoreSpace(code)) {
				return 3;
			} else if (gameRoomRepository.existsNameIgnoreSpace(name)) {
				return 4;
			}
			gameRoomRepository.save(item);
			return 1;
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
	}

	public int delete(long id) {
		try {
			if (!gameRoomRepository.existsById(id)) {
				return -1;
			}
			gameRoomRepository.deleteById(id);
			return 1;
		} catch (DataIntegrityViolationException e) {
			return 2;
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
	}

	public int update(GameRoomEntity item) {
		try {
			String code = item.getRoomCode().trim().replaceAll("\\s+", " ");
			String name = item.getName().trim().replaceAll("\\s+", " ");
			item.setRoomCode(code);
			item.setName(name);
			if (!gameRoomRepository.existsById(item.getId())) {
				return 0;
			}
			if (gameRoomRepository.existsCodeIgnoreSpaceAndIdNot(code, item.getId())) {
				return 3;
			}
			if (gameRoomRepository.existsNameIgnoreSpaceAndIdNot(name, item.getId())) {
				return 4;
			}
			gameRoomRepository.save(item);
			return 1;
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
	}

	public GameRoomEntity getGameRoomById(long id) {
		try {
			return gameRoomRepository.findById(id).orElse(null);
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}

	public boolean checkExistFishRoomConfig(long gameRoomId) {
		try {
			return gameRoomRepository.existsFishRoomConfigByGameRoomId(gameRoomId);
		} catch (Exception e) {
			e.printStackTrace();
			return false;
		}
	}
}
