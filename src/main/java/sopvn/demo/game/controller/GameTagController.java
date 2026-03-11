package sopvn.demo.game.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import sopvn.demo.game.entity.GameTagEntity;
import sopvn.demo.game.service.GameTagService;

@Controller
@RequestMapping("/admin")
public class GameTagController {
	@Autowired
	private GameTagService gameTagService;

	@GetMapping("/gameTag")
	public String listGameTagPaging(@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "10") int size, Model model) {
		try {
			Page<GameTagEntity> pageData = gameTagService.getPaging(page, size);
			model.addAttribute("list", pageData.getContent());
			model.addAttribute("currentPage", page);
			model.addAttribute("pageSize", size);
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

	@GetMapping("/addGameTag")
	public String addGameTag() {
		try {
			return "admin/game/AddGameTag";
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}

	@GetMapping("/deleteGameTag")
	public String deleteGameTag(@RequestParam("id") Long id, RedirectAttributes rdra) {
		try {
			int result = gameTagService.delete(id);
			if (result == 1) {
				rdra.addFlashAttribute("message", "Delete gameTag Success !");
				rdra.addFlashAttribute("type", "success");
				return "redirect:/admin/gameTag";
			} 
			else if (result == 2) {
				rdra.addFlashAttribute("message", "Game Tag already used, cannot delete");
				rdra.addFlashAttribute("type", "error");
				return "redirect:/admin/gameTag";
			}else {
				rdra.addFlashAttribute("message", "Delete fail");
				rdra.addFlashAttribute("type", "error");
				return "redirect:/admin/gameTag";
			}
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}

	@PostMapping("/newGameTag")
	public String newGameTag(GameTagEntity item, RedirectAttributes rdra) {
		try {
			int result = gameTagService.add(item);
			if (result == 1) {
				rdra.addFlashAttribute("message", "Add game tag success !");
				rdra.addFlashAttribute("type", "success");
				return "redirect:/admin/gameTag";
			}
			if (result == 3) {
				rdra.addFlashAttribute("message", "Code already exist !");
				rdra.addFlashAttribute("type", "error");
				return "redirect:/admin/addGameTag";
			}
			if (result == 4) {
				rdra.addFlashAttribute("message", "Game tag name already exist");
				rdra.addFlashAttribute("type", "error");
				return "redirect:/admin/addGameTag";
			}
		} catch (Exception e) {
			e.printStackTrace();
		}
		return "redirect:/admin/addGameTag";
	}

	@GetMapping("/gameTag/{id}")
	public String detailGameTag(@PathVariable Long id, Model model) {
		try {
			model.addAttribute("gameTag", gameTagService.getGameTagById(id));
			return "admin/game/gameTagDetail";
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}

	@PostMapping("/updateGameTag")
	public String updateGameTag(GameTagEntity item, Model model, RedirectAttributes rdra,
			@RequestParam(value = "active", defaultValue = "0") int active) {
		try {
			item.setActive(active);
			int result = gameTagService.update(item);
			if (result == 1) {
				rdra.addFlashAttribute("message", "Update game tag success !");
				rdra.addFlashAttribute("type", "success");
				return "redirect:/admin/gameTag";
			}
			if (result == 3) {
				rdra.addFlashAttribute("message", "Code already exist !");
				rdra.addFlashAttribute("type", "error");
				return "redirect:/admin/gameTag/" + item.getId();
			}
			if (result == 4) {
				rdra.addFlashAttribute("message", "Game tag name already exist !");
				rdra.addFlashAttribute("type", "error");
				return "redirect:/admin/gameTag/" + item.getId();
			}
			model.addAttribute("gameTag", item);
			return "redirect:/admin/gameTag/" + item.getId();
		} catch (Exception e) {
			e.printStackTrace();
			return "redirect:/admin/gameTag/" + item.getId();
		}
	}
}
