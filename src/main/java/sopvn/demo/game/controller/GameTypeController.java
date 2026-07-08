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

import sopvn.demo.game.entity.GameTypeEntity;
import sopvn.demo.game.service.GameTypeService;

@Controller
@RequestMapping("/admin")
public class GameTypeController {
	@Autowired
	private GameTypeService gameTypeService;

	@GetMapping("/gameType")
	public String listGameType(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "10") int size,
			Model model) {
		try {
			Page<GameTypeEntity> pageData = gameTypeService.getPaging(page, size);
			model.addAttribute("list", pageData.getContent());
			model.addAttribute("activeModule", "GAME");
			model.addAttribute("activeTab", "GAME_TYPE");
			model.addAttribute("currentPage", page);
			model.addAttribute("totalPage", pageData.getTotalPages());
			model.addAttribute("pageSize", size);
			return "admin/game/gameType";
		} catch (Exception e) {
			e.printStackTrace();
			model.addAttribute("error", "Không thể tải danh sách Game Type");
			return "admin/error";
		}
	}

	@GetMapping("/addGameType")
	public String addGameType() {
		try {
			return "admin/game/AddGameType";
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}

	@GetMapping("/deleteGameType")
	public String deleteGameType(@RequestParam("id") Long id, RedirectAttributes rdra) {
		try {
			int result = gameTypeService.delete(id);
			if (result == 1) {
				rdra.addFlashAttribute("message", "Delete gameType Success !");
				rdra.addFlashAttribute("type", "success");
				return "redirect:/admin/gameType";
			}
			if (result == 2) {
				rdra.addFlashAttribute("message", "Game type already used, cannot delete");
				rdra.addFlashAttribute("type", "error");
				return "redirect:/admin/gameType";
			} else {
				rdra.addFlashAttribute("message", "Delete fail");
				rdra.addFlashAttribute("type", "error");
				return "redirect:/admin/gameType";
			}
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}

	@PostMapping("/newGameType")
	public String newGameType(GameTypeEntity item, RedirectAttributes rdra,
			@RequestParam(value = "active", defaultValue = "0") int active) {
		try {
			String description = item.getDescription();
			item.setIsActive(active == 1);
			if (description == null || description.trim().isEmpty() || description.equals("<p><br></p>")) {

				rdra.addFlashAttribute("message", "Description cannot be empty!");
				rdra.addFlashAttribute("type", "error");
				return "redirect:/admin/addGameType";
			}

			int result = gameTypeService.add(item);
			if (result == 1) {
				rdra.addFlashAttribute("message", "Add game type success !");
				rdra.addFlashAttribute("type", "success");
				return "redirect:/admin/gameType";
			}
			if (result == 3) {
				rdra.addFlashAttribute("message", "Code already exist !");
				rdra.addFlashAttribute("type", "error");
				return "redirect:/admin/addGameType";
			}
			if (result == 4) {
				rdra.addFlashAttribute("message", "Game type name already exist");
				rdra.addFlashAttribute("type", "error");
				return "redirect:/admin/addGameType";
			}
		} catch (Exception e) {
			e.printStackTrace();
		}
		return "redirect:/admin/addGameType";
	}

	@GetMapping("/gameType/{id}")
	public String detailGameType(@PathVariable Long id, Model model) {
		try {
			model.addAttribute("gameType", gameTypeService.getGameTypeById(id));
			return "admin/game/gameTypeDetail";
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}

	@PostMapping("/updateGameType")
	public String updateGameType(GameTypeEntity item, Model model, RedirectAttributes rdra) {
		try {
			int result = gameTypeService.update(item);
			if (result == 1) {
				rdra.addFlashAttribute("message", "Update game type success !");
				rdra.addFlashAttribute("type", "success");
				return "redirect:/admin/gameType";
			}
			if (result == 3) {
				rdra.addFlashAttribute("message", "Code already exist !");
				rdra.addFlashAttribute("type", "error");
				return "redirect:/admin/gameType/" + item.getId();
			}
			if (result == 4) {
				rdra.addFlashAttribute("message", "Game type name already exist !");
				rdra.addFlashAttribute("type", "error");
				return "redirect:/admin/gameType/" + item.getId();
			}
			model.addAttribute("gameType", item);
			return "redirect:/admin/gameType/" + item.getId();
		} catch (Exception e) {
			e.printStackTrace();
			return "redirect:/admin/gameType/" + item.getId();
		}
	}
}
