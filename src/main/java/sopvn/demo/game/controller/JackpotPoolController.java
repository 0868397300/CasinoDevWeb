package sopvn.demo.game.controller;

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
	public String listJackpot(long gameId, @RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "10") int size, Model model) {
		try {
			Page<JackpotPoolEntity> pageData = jackpotPoolService.getPaging(gameId, page, size);
			GameEntity game = gameService.getGameById(gameId);
			model.addAttribute("list", pageData.getContent());
			model.addAttribute("currentPage", page);
			model.addAttribute("pageSize", size);
			model.addAttribute("game", game);
			model.addAttribute("totalPage", pageData.getTotalPages());
			return "admin/game/jackpotPool";
		} catch (Exception e) {
			e.printStackTrace();
			return "admin/error";
		}
	}
}
