package sopvn.demo.game.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import sopvn.demo.game.entity.GameTypeEntity;
import sopvn.demo.game.service.GameTypeService;

@Controller
@RequestMapping("/admin")
public class GameTypeController {
	@Autowired
	private GameTypeService gameTypeService;
	@GetMapping("/gameType")
	public String listGameType(@RequestParam(defaultValue = "0") int page,
							  @RequestParam(defaultValue = "10") int size,
							  Model model) {
		try {
			Page<GameTypeEntity> pageData = gameTypeService.getPaging(page, size);
			model.addAttribute("list", pageData.getContent());
			model.addAttribute("currentPage", page);
			model.addAttribute("totalPage", pageData.getTotalPages());
			model.addAttribute("activeModule", "GAME");
			model.addAttribute("activeTab", "GAME_TYPE");
			return "admin/game/gameType";
		} catch (Exception e) {
			e.printStackTrace();
			model.addAttribute("error", "Không thể tải danh sách Game Type");
			return "admin/error";
		}
	}
}
