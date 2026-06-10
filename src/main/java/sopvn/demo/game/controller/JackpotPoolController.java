package sopvn.demo.game.controller;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import sopvn.demo.game.entity.GameEntity;
import sopvn.demo.game.entity.JackpotPoolEntity;
import sopvn.demo.game.service.GameService;
import sopvn.demo.game.service.JackpotPoolService;

@Controller
@RequestMapping("/admin")
public class JackpotPoolController {
	@Autowired
	private JackpotPoolService jackpotPoolService;
	@Autowired
	private GameService gameService;
	@GetMapping("/listJackpot")
	public String listJackpot(long gameId, Model model) {
		try {
			List<JackpotPoolEntity> list = jackpotPoolService.getAllByGameId(gameId);
			GameEntity game = gameService.getGameById(gameId);
			model.addAttribute("list", list);
			model.addAttribute("game", game);
			return "admin/game/jackpotPool";
		} catch (Exception e) {
			e.printStackTrace();
			return "admin/error";
		}
	}
}
