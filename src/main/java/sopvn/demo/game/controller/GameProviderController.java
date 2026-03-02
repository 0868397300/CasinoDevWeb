package sopvn.demo.game.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import sopvn.demo.game.entity.GameProviderEntity;
import sopvn.demo.game.service.GameProviderService;

@Controller
@RequestMapping("/admin")
public class GameProviderController {
	@Autowired
	private GameProviderService gameProviderService;
	@GetMapping("/gameProvider")
	public String listGameProvider(
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "10") int size,
			Model model) {
		try {
			Page<GameProviderEntity> pageData = gameProviderService.getPaging(page, size);
			model.addAttribute("list",pageData.getContent());
			model.addAttribute("currentPage", page);
			model.addAttribute("totalPage", pageData.getTotalPages());
			model.addAttribute("activeModule", "GAME");
			model.addAttribute("activeTab", "GAME_PROVIDER");
			return "admin/game/gameProvider";
		} catch (Exception e) {
			e.printStackTrace();
			return "admin/error";
		}
	}
}
