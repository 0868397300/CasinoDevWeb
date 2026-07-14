package sopvn.demo.game.controller;

import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import sopvn.demo.auth.session.AuthSession;
import sopvn.demo.core.service.HomeService;
import sopvn.demo.core.service.WalletService;
import sopvn.demo.game.repository.GameJdbcRepository;
import sopvn.demo.game.service.FishArcadeService;
import sopvn.demo.game.service.GameCatalogService;
import sopvn.demo.game.service.GameRoomPresenceService;

@Controller("slotsGamePlayController")
public class GamePlayController {

    private final GameCatalogService gameCatalogService;
    private final WalletService walletService;
    private final HomeService homeService;
    private final GameJdbcRepository gameJdbcRepository;
    private final FishArcadeService fishArcadeService;
    private final GameRoomPresenceService gameRoomPresenceService;

    public GamePlayController(GameCatalogService gameCatalogService,
                              WalletService walletService,
                              HomeService homeService,
                              GameJdbcRepository gameJdbcRepository,
                              FishArcadeService fishArcadeService,
                              GameRoomPresenceService gameRoomPresenceService) {
        this.gameCatalogService = gameCatalogService;
        this.walletService = walletService;
        this.homeService = homeService;
        this.gameJdbcRepository = gameJdbcRepository;
        this.fishArcadeService = fishArcadeService;
        this.gameRoomPresenceService = gameRoomPresenceService;
    }

    @GetMapping("/games/{code}/play")
    public String play(@PathVariable("code") String code, Model model, HttpSession session) {
        Long userId = AuthSession.getUserId(session);
        if (userId == null) {
            return "redirect:/auth/login?requireLogin=1";
        }

        Long walletId = walletService.ensureWallet(userId);
        long bal = walletService.getAvailableBalance(walletId);

        var game = gameCatalogService.findByCode(code);
        if (game != null) {
            gameJdbcRepository.startGameSession(userId, game.id(), "CHIP");
        }

        model.addAttribute("game", game);
        model.addAttribute("userId", userId);
        model.addAttribute("walletId", walletId);
        model.addAttribute("chipBalance", bal);
        model.addAttribute("pageTitle", game != null ? game.name() : "Game");
        model.addAttribute("vm", homeService.buildHomeVm());

        if (game != null && "SLOTS_MJ_01".equalsIgnoreCase(game.code())) {
            model.addAttribute("contentTemplate", "client/pages/games/slots-mj");
            model.addAttribute("contentFragment", "content");
            return "client/game-layout";
        }

        if (game != null && "QC_01".equalsIgnoreCase(game.code())) {
            model.addAttribute("contentTemplate", "client/pages/games/quyet-chien");
            model.addAttribute("contentFragment", "content");
            return "client/game-layout";
        }

        if (game != null && "BACCARAT_01".equalsIgnoreCase(game.code())) {
            // Render a database-backed room list immediately. The realtime/API layer
            // will enrich these cards after the page loads, but the lobby never stays blank
            // when WebSocket or the advanced round snapshot has a temporary error.
            try {
                model.addAttribute("baccaratRooms", gameJdbcRepository.listBaccaratRooms("BACCARAT_01"));
            } catch (Exception ex) {
                model.addAttribute("baccaratRooms", java.util.List.of());
                model.addAttribute("baccaratLobbyError", "Không thể tải danh sách bàn Baccarat từ database.");
            }
            model.addAttribute("contentTemplate", "client/pages/games/baccarat-lobby");
            model.addAttribute("contentFragment", "content");
            return "client/game-layout";
        }

        if (game != null && "TAIXIU_01".equalsIgnoreCase(game.code())) {
            model.addAttribute("contentTemplate", "client/pages/games/taixiu-lobby");
            model.addAttribute("contentFragment", "content");
            return "client/game-layout";
        }

        if (game != null && "FISH_01".equalsIgnoreCase(game.code())) {
            model.addAttribute("contentTemplate", "client/pages/games/fish-lobby");
            model.addAttribute("contentFragment", "content");
            return "client/game-layout";
        }

        if (game != null && "CRASH_01".equalsIgnoreCase(game.code())) {
            gameRoomPresenceService.joinRoom("CRASH_01", "CRASH_R01", userId);
            model.addAttribute("roomCode", "CRASH_R01");
            model.addAttribute("roomPresenceGameCode", "CRASH_01");
            model.addAttribute("roomPresenceRoomCode", "CRASH_R01");
            model.addAttribute("contentTemplate", "client/pages/games/crash-room");
            model.addAttribute("contentFragment", "content");
            return "client/game-layout";
        }

        model.addAttribute("contentTemplate", "client/pages/games/coming-soon");
        model.addAttribute("contentFragment", "content");
        return "client/game-layout";
    }

    @GetMapping("/games/TAIXIU_01/play/{roomCode}")
    public String playTaiXiuRoom(@PathVariable String roomCode, Model model, HttpSession session) {
        Long userId = AuthSession.getUserId(session);
        if (userId == null) {
            return "redirect:/auth/login?requireLogin=1";
        }

        if (!gameJdbcRepository.isActiveRoom("TAIXIU_01", roomCode)) {
            return "redirect:/games/TAIXIU_01/play?roomClosed=1";
        }

        Long walletId = walletService.ensureWallet(userId);
        long bal = walletService.getAvailableBalance(walletId);

        var game = gameCatalogService.findByCode("TAIXIU_01");
        if (game != null) {
            gameJdbcRepository.startGameSession(userId, game.id(), "CHIP");
        }

        model.addAttribute("game", game);
        model.addAttribute("userId", userId);
        model.addAttribute("walletId", walletId);
        model.addAttribute("chipBalance", bal);
        model.addAttribute("pageTitle", game != null ? game.name() : "Tài Xỉu");
        model.addAttribute("vm", homeService.buildHomeVm());
        gameRoomPresenceService.joinRoom("TAIXIU_01", roomCode, userId);

        model.addAttribute("roomCode", roomCode);
        model.addAttribute("roomPresenceGameCode", "TAIXIU_01");
        model.addAttribute("roomPresenceRoomCode", roomCode);
        model.addAttribute("contentTemplate", "client/pages/games/taixiu-room");
        model.addAttribute("contentFragment", "content");
        return "client/game-layout";
    }

    @GetMapping("/games/BACCARAT_01/play/{roomCode}")
    public String playBaccaratRoom(@PathVariable String roomCode, Model model, HttpSession session) {
        Long userId = AuthSession.getUserId(session);
        if (userId == null) {
            return "redirect:/auth/login?requireLogin=1";
        }

        if (!gameJdbcRepository.isActiveRoom("BACCARAT_01", roomCode)) {
            return "redirect:/games/BACCARAT_01/play?roomClosed=1";
        }

        Long walletId = walletService.ensureWallet(userId);
        long bal = walletService.getAvailableBalance(walletId);

        var game = gameCatalogService.findByCode("BACCARAT_01");
        if (game != null) {
            gameJdbcRepository.startGameSession(userId, game.id(), "CHIP");
        }

        model.addAttribute("game", game);
        model.addAttribute("userId", userId);
        model.addAttribute("walletId", walletId);
        model.addAttribute("chipBalance", bal);
        model.addAttribute("pageTitle", game != null ? game.name() : "Baccarat AI");
        model.addAttribute("vm", homeService.buildHomeVm());
        gameRoomPresenceService.joinRoom("BACCARAT_01", roomCode, userId);

        model.addAttribute("roomCode", roomCode);
        model.addAttribute("roomPresenceGameCode", "BACCARAT_01");
        model.addAttribute("roomPresenceRoomCode", roomCode);
        model.addAttribute("contentTemplate", "client/pages/games/baccarat-room");
        model.addAttribute("contentFragment", "content");
        return "client/game-layout";
    }

    @GetMapping("/games/FISH_01/play/{roomCode}")
    public String playFishRoom(@PathVariable String roomCode, Model model, HttpSession session) {
        Long userId = AuthSession.getUserId(session);
        if (userId == null) {
            return "redirect:/auth/login?requireLogin=1";
        }

        if (!gameJdbcRepository.isActiveRoom("FISH_01", roomCode)) {
            return "redirect:/games/FISH_01/play?roomClosed=1";
        }

        Long walletId = walletService.ensureWallet(userId);
        long bal = walletService.getAvailableBalance(walletId);

        var game = gameCatalogService.findByCode("FISH_01");
        if (game != null) {
            gameJdbcRepository.startGameSession(userId, game.id(), "CHIP");
        }

        fishArcadeService.prepareRoom(roomCode, userId);
        gameRoomPresenceService.joinRoom("FISH_01", roomCode, userId);

        model.addAttribute("game", game);
        model.addAttribute("userId", userId);
        model.addAttribute("walletId", walletId);
        model.addAttribute("chipBalance", bal);
        model.addAttribute("pageTitle", game != null ? game.name() : "Bắn cá");
        model.addAttribute("vm", homeService.buildHomeVm());
        model.addAttribute("roomCode", roomCode);
        model.addAttribute("roomPresenceGameCode", "FISH_01");
        model.addAttribute("roomPresenceRoomCode", roomCode);
        model.addAttribute("contentTemplate", "client/pages/games/fish-room");
        model.addAttribute("contentFragment", "content");
        return "client/game-layout";
    }
}