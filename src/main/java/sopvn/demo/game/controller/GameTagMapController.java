package sopvn.demo.game.controller;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import sopvn.demo.game.entity.GameEntity;
import sopvn.demo.game.entity.GameTagEntity;
import sopvn.demo.game.entity.GameTagMapEntity;
import sopvn.demo.game.entity.GameTypeEntity;
import sopvn.demo.game.service.GameService;
import sopvn.demo.game.service.GameTagMapService;
import sopvn.demo.game.service.GameTagService;

@Controller
@RequestMapping("/admin")
public class GameTagMapController {
	@Autowired
	private GameTagMapService gameTagMapService;
	@Autowired
	private GameService gameService;
	@Autowired
	private GameTagService gameTagService;

	@GetMapping("/gameTagMap")
	public String listGameTagMapPaging(@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "10") int size, Model model, int gameId) {
		try {
			GameEntity game = gameService.getGameById(gameId);
			Page<GameTagMapEntity> pageData = gameTagMapService.findAllPaging(gameId, page, size);
			model.addAttribute("list", pageData.getContent());
			model.addAttribute("currentPage", page);
			model.addAttribute("pageSize", size);
			model.addAttribute("totalPage", pageData.getTotalPages());
			model.addAttribute("game", game);
			return "admin/game/gameTagMap";
		} catch (Exception e) {
			e.printStackTrace();
			model.addAttribute("error", "Unable to load the Game Tag list");
			return "admin/error";
		}
	}

	@GetMapping("/addGameTagMap")
	public String addGameTagMap(Long gameId, Model model) {
		try {
			List<GameTagEntity> listGameTag = gameTagService.getActiveTag(1);
			model.addAttribute("tags", listGameTag);
			GameEntity game = gameService.getGameById(gameId);
			model.addAttribute("game", game);
			return "admin/game/AddGameTagMap";
		} catch (Exception e) {
			e.printStackTrace();
			return "admin/error";
		}
	}

	@GetMapping("/deleteGameTagMap")
	public String deleteGameTag(@RequestParam("id") long id, long gameId, RedirectAttributes rdra) {
		try {
			int result = gameTagMapService.delete(gameId, id);
			if (result == 1) {
				rdra.addFlashAttribute("message", "Delete gameTagMap Success !");
				rdra.addFlashAttribute("type", "success");
				return "redirect:/admin/gameTagMap?gameId=" + gameId;
			} else if (result == 2) {
				rdra.addFlashAttribute("message", "Game Tag already used, cannot delete");
				rdra.addFlashAttribute("type", "error");
				return "redirect:/admin/gameTagMap?gameId=" + gameId;
			} else {
				rdra.addFlashAttribute("message", "Delete fail");
				rdra.addFlashAttribute("type", "error");
				return "redirect:/admin/gameTagMap?gameId=" + gameId;
			}
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}

	@PostMapping("/newGameTagMap")
	public String newGameTag(
	        @RequestParam Long gameId,
	        @RequestParam(required = false) List<Long> tagIds,
	        RedirectAttributes rdra) {

	    try {
	        // ❗ Case 1: nothing selected
	        if (tagIds == null || tagIds.isEmpty()) {
	            rdra.addFlashAttribute("message", "Please choose at least one tag!");
	            rdra.addFlashAttribute("type", "error");
	            return "redirect:/admin/gameTagMap?gameId=" + gameId;
	        }

	        int successCount = 0;
	        int duplicateCount = 0;

	        for (Long tagId : tagIds) {
	            int result = gameTagMapService.addGameTagMap(gameId, tagId);

	            if (result == 1) successCount++;
	            if (result == 2) duplicateCount++;
	        }

	        // 🎯 Case 2: all selected tags are duplicates
	        if (successCount == 0 && duplicateCount > 0) {
	            rdra.addFlashAttribute("message", "All selected tags already exist!");
	            rdra.addFlashAttribute("type", "error");
	        }
	        // 🎯 Case 3: some tags added and some duplicates
	        else if (successCount > 0 && duplicateCount > 0) {
	            rdra.addFlashAttribute("message",
	                    "Added " + successCount + " tags, but " + duplicateCount + " already existed!");
	            rdra.addFlashAttribute("type", "warning");
	        }
	        // 🎯 Case 4: all tags added successfully
	        else {
	            rdra.addFlashAttribute("message", "Add game tag map success!");
	            rdra.addFlashAttribute("type", "success");
	        }

	        return "redirect:/admin/gameTagMap?gameId=" + gameId;

	    } catch (Exception e) {
	        e.printStackTrace();
	    }

	    return "redirect:/admin/addGameTagMap";
	}
}