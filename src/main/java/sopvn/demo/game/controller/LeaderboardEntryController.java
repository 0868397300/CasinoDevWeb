package sopvn.demo.game.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import sopvn.demo.game.entity.LeaderboardEntity;
import sopvn.demo.game.entity.LeaderboardEntryEntity;
import sopvn.demo.game.service.LeaderBoardService;
import sopvn.demo.game.service.LeaderboardEntryService;
@Controller
@RequestMapping("/admin")
public class LeaderboardEntryController {
	@Autowired
	private LeaderboardEntryService leaderBoardEntryService;
	@Autowired
	private LeaderBoardService leaderboardService;
	@GetMapping("/leaderBoardEntry")
	public String listLeaderboardEntry(@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "10") int size, Model model, @RequestParam Long leaderboardId) {
		try {
			LeaderboardEntity leaderboard = leaderboardService.getLeaderboardById(leaderboardId);
			Page<LeaderboardEntryEntity> pageData = leaderBoardEntryService.getPaging(leaderboardId, page, size);
			model.addAttribute("list", pageData.getContent());
			model.addAttribute("currentPage", page);
			model.addAttribute("totalPage", pageData.getTotalPages());
			model.addAttribute("pageSize", size);
			model.addAttribute("leaderboard", leaderboard);
			model.addAttribute("gameId", leaderboard.getGame().getId());
			model.addAttribute("leaderboardId", leaderboardId);
			return "admin/game/leaderBoardEntry";
		} catch (Exception e) {
			e.printStackTrace();
			model.addAttribute("error", "Unable to load the Leaderboard Entry list");
			return "admin/error";
		}
	}
}