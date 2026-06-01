package sopvn.demo.game.controller;

import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import sopvn.demo.auth.session.AuthSession;
import sopvn.demo.game.service.FishArcadeService;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/games/FISH_01")
public class FishArcadeApiController {

    private final FishArcadeService fishArcadeService;

    public FishArcadeApiController(FishArcadeService fishArcadeService) {
        this.fishArcadeService = fishArcadeService;
    }

    @GetMapping("/rooms")
    public ResponseEntity<?> rooms() {
        return ResponseEntity.ok(fishArcadeService.listRoomsSnapshot());
    }

    @GetMapping("/rooms/{roomCode}/state")
    public ResponseEntity<?> state(@PathVariable String roomCode, HttpSession session) {
        return ResponseEntity.ok(fishArcadeService.getRoomStateSnapshot(roomCode, AuthSession.getUserId(session)));
    }

    @PostMapping("/rooms/{roomCode}/join")
    public ResponseEntity<?> join(@PathVariable String roomCode, HttpSession session) {
        Long userId = requireUser(session);
        fishArcadeService.prepareRoom(roomCode, userId);
        return ResponseEntity.ok(fishArcadeService.getRoomStateSnapshot(roomCode, userId));
    }

    @PostMapping("/rooms/{roomCode}/leave")
    public ResponseEntity<?> leave(@PathVariable String roomCode, HttpSession session) {
        Long userId = AuthSession.getUserId(session);
        if (userId != null) {
            fishArcadeService.leaveRoom(roomCode, userId);
        }
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/rooms/{roomCode}/fire")
    public ResponseEntity<?> fire(@PathVariable String roomCode,
                                  @RequestBody(required = false) FishArcadeService.FishFireRequest request,
                                  HttpSession session) {
        Long userId = requireUser(session);
        try {
            var result = fishArcadeService.fire(roomCode, userId, request);
            return ResponseEntity.ok(actionPayload(roomCode, userId,
                    result.killed() ? "Trúng cá" : "Khai hỏa",
                    result.announcement(),
                    result.payout() + result.jackpotWin() - result.bulletCost(),
                    result));
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage(), ex);
        } catch (IllegalStateException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, ex.getMessage(), ex);
        }
    }

    @PostMapping("/rooms/{roomCode}/cannon")
    public ResponseEntity<?> cannon(@PathVariable String roomCode,
                                    @RequestBody(required = false) FishArcadeService.CannonRequest request,
                                    HttpSession session) {
        try {
            return ResponseEntity.ok(fishArcadeService.updateCannonLevel(roomCode, requireUser(session), request));
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage(), ex);
        }
    }

    @PostMapping("/rooms/{roomCode}/auto")
    public ResponseEntity<?> auto(@PathVariable String roomCode,
                                  @RequestBody(required = false) FishArcadeService.ToggleRequest request,
                                  HttpSession session) {
        return ResponseEntity.ok(fishArcadeService.toggleAuto(roomCode, requireUser(session), request));
    }

    @PostMapping("/rooms/{roomCode}/lock")
    public ResponseEntity<?> lock(@PathVariable String roomCode,
                                  @RequestBody(required = false) FishArcadeService.ToggleRequest request,
                                  HttpSession session) {
        return ResponseEntity.ok(fishArcadeService.toggleLock(roomCode, requireUser(session), request));
    }

    @PostMapping("/rooms/{roomCode}/target")
    public ResponseEntity<?> target(@PathVariable String roomCode,
                                    @RequestBody FishArcadeService.LockTargetRequest request,
                                    HttpSession session) {
        try {
            return ResponseEntity.ok(fishArcadeService.lockTarget(roomCode, requireUser(session), request));
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage(), ex);
        }
    }

    @PostMapping("/rooms/{roomCode}/skill")
    public ResponseEntity<?> skill(@PathVariable String roomCode,
                                   @RequestBody FishArcadeService.SkillRequest request,
                                   HttpSession session) {
        Long userId = requireUser(session);
        try {
            var result = fishArcadeService.useSkill(roomCode, userId, request);
            return ResponseEntity.ok(actionPayload(roomCode, userId,
                    result.skillName(),
                    result.announcement(),
                    result.payout(),
                    result));
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage(), ex);
        } catch (IllegalStateException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, ex.getMessage(), ex);
        }
    }

    private Map<String, Object> actionPayload(String roomCode, Long userId, String title, String message, long delta, Object result) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("ok", true);
        payload.put("title", title);
        payload.put("message", message);
        payload.put("delta", delta);
        payload.put("state", fishArcadeService.getRoomStateSnapshot(roomCode, userId));
        payload.put("result", result);
        return payload;
    }

    private Long requireUser(HttpSession session) {
        Long userId = AuthSession.getUserId(session);
        if (userId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Vui lòng đăng nhập để chơi bắn cá.");
        }
        return userId;
    }
}
