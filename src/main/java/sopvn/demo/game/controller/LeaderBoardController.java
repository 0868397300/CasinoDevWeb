package sopvn.demo.game.controller;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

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
import sopvn.demo.game.entity.GameEntity;
import sopvn.demo.game.entity.LeaderboardEntity;
import sopvn.demo.game.service.GameService;
import sopvn.demo.game.service.LeaderBoardService;

@Controller
@RequestMapping("/admin")
public class LeaderBoardController {
	@Autowired
	private LeaderBoardService leaderBoardService;
	@Autowired
	private GameService gameService;

	@GetMapping("/leaderBoard")
	public String listLeaderboard(@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "10") int size, Model model, @RequestParam Long gameId) {
		try {
			GameEntity game = gameService.getGameById(gameId);
			Page<LeaderboardEntity> pageData = leaderBoardService.getPaging(gameId, page, size);
			model.addAttribute("list", pageData.getContent());
			model.addAttribute("currentPage", page);
			model.addAttribute("totalPage", pageData.getTotalPages());
			model.addAttribute("pageSize", size);
			model.addAttribute("gameId", gameId);
			model.addAttribute("game", game);
			return "admin/game/leaderBoard";
		} catch (Exception e) {
			e.printStackTrace();
			model.addAttribute("error", "Không thể tải danh sách LeaderBoard");
			return "admin/error";
		}
	}

	@GetMapping("/addLeaderboard")
	public String addLeaderBoard(@RequestParam Long gameId, Model model) {
		try {
			model.addAttribute("gameId", gameId);
			return "admin/game/AddLeaderboard";
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}

	@PostMapping("/newLeaderboard")
	public String newLeaderboard(LeaderboardEntity item, RedirectAttributes rdra, @RequestParam Long gameId) {
		try {
			GameEntity game = gameService.getGameById(gameId);

			if (game == null) {
				rdra.addFlashAttribute("message", "Game not found.");
				rdra.addFlashAttribute("type", "error");

				return "redirect:/admin/gameAdmin";
			}

			item.setGame(game);

			int result = leaderBoardService.add(item);

			if (result == 1) {
				rdra.addFlashAttribute("message", "Leaderboard added successfully.");
				rdra.addFlashAttribute("type", "success");

				return "redirect:/admin/leaderBoard?gameId=" + gameId;
			}

			String message = switch (result) {

			case 2 -> "A leaderboard already exists for this time period.";

			case 3 -> "The end date must be after or equal to the start date.";

			case 4 -> "Weekly leaderboard must start on Monday and end on Sunday.";

			case 5 ->
				"Monthly leaderboard must start on the first day of the month and end on the last day of the month.";

			case 6 -> "Cannot create a leaderboard for a period that has already started or passed.";

			default -> "Unable to add the leaderboard.";
			};
			rdra.addFlashAttribute("message", message);
			rdra.addFlashAttribute("type", "error");

			return "redirect:/admin/addLeaderboard?gameId=" + gameId;

		} catch (Exception exception) {
			exception.printStackTrace();

			rdra.addFlashAttribute("message", "An error occurred while adding the leaderboard.");
			rdra.addFlashAttribute("type", "error");

			return "redirect:/admin/addLeaderboard?gameId=" + gameId;
		}
	}

	//
	@GetMapping("/deleteLeaderBoard")
	public String deleteLeaderboard(@RequestParam("id") Long id, RedirectAttributes rdra, @RequestParam Long gameId) {
		try {
			int result = leaderBoardService.delete(id);
			if (result == 1) {
				rdra.addFlashAttribute("message", "Delete leaderBoard Success !");
				rdra.addFlashAttribute("type", "success");
				return "redirect:/admin/leaderBoard?gameId=" + gameId;
			}
			if (result == 2) {
				rdra.addFlashAttribute("message", "Game type already used, cannot delete");
				rdra.addFlashAttribute("type", "error");
				return "redirect:/admin/addLeaderboard?gameId=" + gameId;
			} else {
				rdra.addFlashAttribute("message", "Delete fail");
				rdra.addFlashAttribute("type", "error");
				return "redirect:/admin/addLeaderboard?gameId=" + gameId;
			}
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}

	@GetMapping("/leaderBoard/{id}")
	public String detailLeaderBoard(@PathVariable Long id, Model model, @RequestParam Long gameId) {
		try {
			LeaderboardEntity lb = leaderBoardService.getLeaderboardById(id);
			model.addAttribute("leaderBoard", lb);
			model.addAttribute("gameId", gameId);
			return "admin/game/leaderBoardDetail";
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}

	@PostMapping("/updateLeaderboard")
	public String updateLeaderboard(LeaderboardEntity item, RedirectAttributes rdra, @RequestParam Long gameId) {
		try {
			if (item == null || item.getId() == null) {
				rdra.addFlashAttribute("message", "The leaderboard ID is required.");
				rdra.addFlashAttribute("type", "error");

				return "redirect:/admin/leaderBoard?gameId=" + gameId;
			}

			GameEntity game = gameService.getGameById(gameId);

			if (game == null) {
				rdra.addFlashAttribute("message", "Game not found.");
				rdra.addFlashAttribute("type", "error");

				return "redirect:/admin/gameAdmin";
			}

			item.setGame(game);

			int result = leaderBoardService.update(item);

			if (result == 1) {
				rdra.addFlashAttribute("message", "Leaderboard updated successfully.");
				rdra.addFlashAttribute("type", "success");

				return "redirect:/admin/leaderBoard?gameId=" + gameId;
			}

			String message = switch (result) {

			case 2 -> "A leaderboard already exists for this time period.";

			case 3 -> "The end date must be after or equal to the start date.";

			case 4 -> "Weekly leaderboard must start on Monday and end on Sunday.";

			case 5 ->
				"Monthly leaderboard must start on the first day of the month and end on the last day of the month.";

			case 6 -> "Cannot update a leaderboard whose period has already started or passed.";

			case 0 -> "Leaderboard not found or invalid data.";

			default -> "Unable to update the leaderboard.";
			};

			rdra.addFlashAttribute("message", message);
			rdra.addFlashAttribute("type", "error");

			return "redirect:/admin/leaderBoard/" + item.getId() + "?gameId=" + gameId;

		} catch (Exception exception) {
			exception.printStackTrace();

			rdra.addFlashAttribute("message", "An error occurred while updating the leaderboard.");
			rdra.addFlashAttribute("type", "error");

			return "redirect:/admin/leaderBoard?gameId=" + gameId;
		}
	}
}
