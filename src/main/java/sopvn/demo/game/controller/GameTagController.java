package sopvn.demo.game.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import sopvn.demo.game.entity.GameTagEntity;
import sopvn.demo.game.repository.GameTagRepository;
import sopvn.demo.game.service.GameTagService;

@Controller
@RequestMapping("/admin")
public class GameTagController {
	@Autowired
	private GameTagService gameTagService;
	@GetMapping("/gameTag")
	public String listGameTagPaging(
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "10") int size,
			Model model) {
		try {
			Page<GameTagEntity> pageData = gameTagService.getPaging(page, size);
			model.addAttribute("list", pageData.getContent());
			model.addAttribute("currentPage", page);
			model.addAttribute("totalPage", pageData.getTotalPages());
			model.addAttribute("activeModule", "GAME");
			model.addAttribute("activeTab", "GAME_TAG");
			return "admin/game/gameTag";
		} catch (Exception e) {
			e.printStackTrace();
			 model.addAttribute("error", "Không thể tải danh sách Game Tag");
		     return "admin/error";
		}
	}
}
