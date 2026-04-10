package sopvn.demo.gamedt.controller;

import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import sopvn.demo.auth.session.AuthSession;
import sopvn.demo.gamedt.dto.plinko.PlinkoDropRequest;
import sopvn.demo.gamedt.dto.plinko.PlinkoStateResponse;
import sopvn.demo.gamedt.service.PlinkoGameService;

@RestController
@RequestMapping("/api/gamedt/plinko")
public class PlinkoApiController {

    private final PlinkoGameService plinkoGameService;

    public PlinkoApiController(PlinkoGameService plinkoGameService) {
        this.plinkoGameService = plinkoGameService;
    }

    private static Long requireLogin(HttpSession session) {
        Long userId = AuthSession.getUserId(session);
        if (userId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please login to play");
        }
        return userId;
    }

    @GetMapping("/state")
    public ResponseEntity<PlinkoStateResponse> state(HttpSession session) {
        Long userId = requireLogin(session);
        return ResponseEntity.ok(plinkoGameService.getState(userId));
    }

    @PostMapping("/drop")
    public ResponseEntity<PlinkoStateResponse> drop(@RequestBody PlinkoDropRequest req, HttpSession session) {
        Long userId = requireLogin(session);
        return ResponseEntity.ok(plinkoGameService.drop(userId, req));
    }
}