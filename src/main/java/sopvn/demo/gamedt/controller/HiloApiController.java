package sopvn.demo.gamedt.controller;

import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import sopvn.demo.auth.session.AuthSession;
import sopvn.demo.gamedt.dto.hilo.HiloActionResponse;
import sopvn.demo.gamedt.dto.hilo.HiloPickRequest;
import sopvn.demo.gamedt.dto.hilo.HiloStartRequest;
import sopvn.demo.gamedt.service.HiLoGameService;

@RestController
@RequestMapping("/api/gamedt/hilo")
public class HiloApiController {

    private final HiLoGameService hiLoGameService;

    public HiloApiController(HiLoGameService hiLoGameService) {
        this.hiLoGameService = hiLoGameService;
    }

    private static Long requireLogin(HttpSession session) {
        Long userId = AuthSession.getUserId(session);
        if (userId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please login to play");
        }
        return userId;
    }

    private static String sessionKey(HttpSession session, Long userId) {
        return "HILO:" + userId + ":" + session.getId();
    }

    @GetMapping("/state")
    public ResponseEntity<HiloActionResponse> state(HttpSession session) {
        Long userId = requireLogin(session);
        return ResponseEntity.ok(hiLoGameService.getState(sessionKey(session, userId), userId));
    }

    @PostMapping("/start")
    public ResponseEntity<HiloActionResponse> start(@RequestBody HiloStartRequest req, HttpSession session) {
        Long userId = requireLogin(session);
        return ResponseEntity.ok(hiLoGameService.start(sessionKey(session, userId), userId, req.stake()));
    }

    @PostMapping("/pick")
    public ResponseEntity<HiloActionResponse> pick(@RequestBody HiloPickRequest req, HttpSession session) {
        Long userId = requireLogin(session);
        return ResponseEntity.ok(hiLoGameService.pick(sessionKey(session, userId), userId, req.option()));
    }

    @PostMapping("/skip")
    public ResponseEntity<HiloActionResponse> skip(HttpSession session) {
        Long userId = requireLogin(session);
        return ResponseEntity.ok(hiLoGameService.skip(sessionKey(session, userId), userId));
    }

    @PostMapping("/cashout")
    public ResponseEntity<HiloActionResponse> cashout(HttpSession session) {
        Long userId = requireLogin(session);
        return ResponseEntity.ok(hiLoGameService.cashout(sessionKey(session, userId), userId));
    }
}