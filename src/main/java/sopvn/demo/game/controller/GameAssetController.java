package sopvn.demo.game.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import sopvn.demo.game.entity.GameAssetEntity;
import sopvn.demo.game.entity.GameEntity;
import sopvn.demo.game.service.GameAssetService;
import sopvn.demo.game.service.GameService;

@Controller
@RequestMapping("/admin")
public class GameAssetController {
	@Autowired
	private GameAssetService gameAssetService;
	@Autowired
	private GameService gameService;
	@GetMapping("/listGameAsset")
	public String listGameAsset(long gameId, @RequestParam(defaultValue = "0") int page, 
			@RequestParam(defaultValue = "10")int size, Model model) {
		try {
			Page<GameAssetEntity> pageData = gameAssetService.getPagingByGameId(gameId, page, size);
			GameEntity game = gameService.getGameById(gameId);
			model.addAttribute("list", pageData.getContent());
			model.addAttribute("currentPage", page);
			model.addAttribute("pageSize", size);
			model.addAttribute("totalPage", pageData.getTotalPages());
			model.addAttribute("gameId", gameId);
			model.addAttribute("game", game);
			return "admin/game/GameAsset";
		} catch (Exception e) {
			e.printStackTrace();
			return "admin/error";
		}
	}
	@GetMapping("/addGameAsset")
	public String addGameAsset(@RequestParam("gameId")long gameId, Model model) {
		try {
			GameEntity game = gameService.getGameById(gameId);
			model.addAttribute("game", game);
			return "admin/game/addGameAsset";
		} catch (Exception e) {
			e.printStackTrace();
			return "admin/error";
		}
	}
	@GetMapping("/deleteGameAsset")
	public String deleteGameAsset(@RequestParam("id") Long id, @RequestParam("gameId") Long gameId, RedirectAttributes rdra) {
		try {
			int result = gameAssetService.delete(id);
			if(result == 1) {
				rdra.addFlashAttribute("message", "Delete game asset success !");
				rdra.addFlashAttribute("type", "success");
			}else if(result == 0) {
				rdra.addFlashAttribute("message", "Delete fail !");
				rdra.addFlashAttribute("type", "error");
			}
			return "redirect:/admin/listGameAsset?gameId=" + gameId ;
		} catch (Exception e) {
			e.printStackTrace();
			return "admin/error";
		}
	}
	@PostMapping("/newGameAsset")
	public String newGameAsset() {
		try {
			return "admin/game/GameAsset";
		} catch (Exception e) {
			e.printStackTrace();
			return "admin/error";
		}
	}
}
