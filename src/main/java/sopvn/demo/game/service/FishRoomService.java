package sopvn.demo.game.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import sopvn.demo.game.entity.FishRoomEntity;
import sopvn.demo.game.repository.FishRoomRepository;

@Service
public class FishRoomService {
	@Autowired
	private FishRoomRepository fishRoomRepository;
	public int Add(FishRoomEntity item) {
		try {
			String code = item.getSceneCode().trim().replaceAll("\\s+", " ");
			String name = item.getSceneName().trim().replaceAll("\\s+", " ");
			item.setSceneCode(code);
			item.setSceneName(name);
			if(fishRoomRepository.existsSceneCodeIgnoreSpace(code)) {
				return 2;
			}
			if(fishRoomRepository.existsSceneNameIgnoreSpace(name)) {
				return 3;
			}
			fishRoomRepository.save(item);
			return 1;
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
	}
	public int delete(long id) {
		try {
			if (!fishRoomRepository.existsById(id)) {
				return 0;
			}
			fishRoomRepository.deleteById(id);
			return 1;
		} catch (DataIntegrityViolationException e) {
			return 2;
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
	}
	public int update(FishRoomEntity item) {
		try {
			String code = item.getSceneCode().trim().replaceAll("\\s+", " ");
			String name = item.getSceneName().trim().replaceAll("\\s+", " ");
			item.setSceneCode(code);
			item.setSceneName(name);
			if(!fishRoomRepository.existsById(item.getId())) {
				return 0;
			}
			if(fishRoomRepository.existsSceneCodeIgnoreSpaceAndIdNot(code, item.getId())) {
				return 2;
			}
			if(fishRoomRepository.existsSceneNameIgnoreSpaceAndIdNot(name, item.getId())) {
				return 3;
			}
			fishRoomRepository.save(item);
			return 1;
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
	}
	
}
