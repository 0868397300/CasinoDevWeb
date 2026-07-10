package sopvn.demo.game.controller;

import jakarta.servlet.http.HttpSession;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import sopvn.demo.auth.session.AuthSession;
import sopvn.demo.game.service.GameRoomPresenceService;

import java.util.Map;

@RestController
@RequestMapping("/api/games/room-presence")
public class GameRoomPresenceController {

    private final GameRoomPresenceService presenceService;

    public GameRoomPresenceController(GameRoomPresenceService presenceService) {
        this.presenceService = presenceService;
    }

    @PostMapping("/join")
    public ResponseEntity<?> join(@RequestParam String gameCode,
                                  @RequestParam String roomCode,
                                  HttpSession session) {
        Long userId = AuthSession.getUserId(session);
        presenceService.joinRoom(gameCode, roomCode, userId);
        return ResponseEntity.ok(Map.of("ok", true));
    }

    @PostMapping("/heartbeat")
    public ResponseEntity<?> heartbeat(@RequestParam String gameCode,
                                       @RequestParam String roomCode,
                                       HttpSession session) {
        Long userId = AuthSession.getUserId(session);
        presenceService.heartbeat(gameCode, roomCode, userId);
        return ResponseEntity.ok(Map.of("ok", true));
    }

    @PostMapping("/leave")
    public ResponseEntity<?> leave(@RequestParam String gameCode,
                                   @RequestParam String roomCode,
                                   HttpSession session) {
        Long userId = AuthSession.getUserId(session);
        presenceService.leaveRoom(gameCode, roomCode, userId);
        return ResponseEntity.ok(Map.of("ok", true));
    }
}
