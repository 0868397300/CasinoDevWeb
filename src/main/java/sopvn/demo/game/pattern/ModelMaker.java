package sopvn.demo.game.pattern;

import java.util.List;

import sopvn.demo.game.dto.GameTag;
import sopvn.demo.game.dto.PageView;
import sopvn.demo.game.repository.GameTagRepository;

public class ModelMaker {
	private static ModelMaker _instance = null;
	private static GameTagRepository gameTagRepo;
	private ModelMaker() {}
	public static ModelMaker Instance() {
		if(_instance == null) {
			_instance = new ModelMaker();
		}
		return _instance;
	}
	public List<GameTag> GetAllPagingGameTag(PageView item){
		try {
			return gameTagRepo.Instance().GetListGameTagPaging(item);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return null;
	}
}
