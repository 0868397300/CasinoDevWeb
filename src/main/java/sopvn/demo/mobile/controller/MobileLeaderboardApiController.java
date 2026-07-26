package sopvn.demo.mobile.controller;

import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import sopvn.demo.game.service.GameService;
import sopvn.demo.game.service.LeaderBoardService;
import sopvn.demo.mobile.auth.MobileAuthService;

@RestController
public class MobileLeaderboardApiController {
	private final GameService gameService;
	private final LeaderBoardService leaderBoardService;
	private final MobileAuthService mobileAuthService;

	MobileLeaderboardApiController(GameService gameService, LeaderBoardService leaderBoardService,
			MobileAuthService mobileAuthService) {
		this.gameService = gameService;
		this.leaderBoardService = leaderBoardService;
		this.mobileAuthService = mobileAuthService;
	}

	@GetMapping("/api/mobile/leaderboards/games")
	public Map<String, Object> getActiveGames() {
		Map<String, Object> response = new LinkedHashMap<>();
		response.put("ok", true);
		response.put("games", gameService.getActiveGames());
		return response;
	}

	@GetMapping("/api/mobile/leaderboards")
	public Map<String, Object> getLeaderboard(@RequestParam(value = "scope", defaultValue = "WEEKLY") String scope,

			@RequestParam(value = "gameCode") String gameCode,

			@RequestParam(value = "limit", defaultValue = "10") int limit,

			@RequestHeader(value = "Authorization") String authorization) {
		Long currentUserId = mobileAuthService.validateAccessToken(authorization).userId();

		return leaderBoardService.getLeaderboardApiResponse(scope, gameCode, limit, currentUserId);
	}

}