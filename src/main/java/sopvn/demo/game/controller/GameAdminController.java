package sopvn.demo.game.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import sopvn.demo.game.entity.GameEntity;
import sopvn.demo.game.service.GameService;

@Controller
@RequestMapping("/admin")
public class GameAdminController {
	@Autowired
	private GameService gameService;
	@GetMapping("/gameAdmin")
	public String listGame(@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "10") int size, Model model) {
		try {
			Page<GameEntity> pageData = gameService.getPaging(page, size);
			model.addAttribute("list", pageData.getContent());
			model.addAttribute("currentPage", page);
			model.addAttribute("totalPage", pageData.getTotalPages());
			model.addAttribute("pageSize", size);
			return "admin/game/game";
		} catch (Exception e) {
			e.printStackTrace();
			model.addAttribute("error", "Không thể tải danh sách Game ");
			return "admin/error";
		}
	}
}
