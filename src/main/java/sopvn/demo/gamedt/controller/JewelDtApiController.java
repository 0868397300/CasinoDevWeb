package sopvn.demo.gamedt.controller;

import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import sopvn.demo.auth.session.AuthSession;
import sopvn.demo.gamedt.dto.jewel.JewelStartRequest;
import sopvn.demo.gamedt.dto.jewel.JewelStateResponse;
import sopvn.demo.gamedt.service.JewelGameService;

@RestController
@RequestMapping("/api/gamedt/jewel")
public class JewelDtApiController {

    private final JewelGameService service;

    public JewelDtApiController(JewelGameService service) {
        this.service = service;
    }

    private static Long requireLogin(HttpSession session) {
        Long userId = AuthSession.getUserId(session);
        if (userId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please login to play");
        }
        return userId;
    }

    @GetMapping("/state")
    public ResponseEntity<JewelStateResponse> state(HttpSession session) {
        return ResponseEntity.ok(service.state(requireLogin(session)));
    }

    @PostMapping("/start")
    public ResponseEntity<JewelStateResponse> start(@RequestBody JewelStartRequest request, HttpSession session) {
        return ResponseEntity.ok(service.start(requireLogin(session), request));
    }

    @PostMapping("/click")
    public ResponseEntity<JewelStateResponse> click(HttpSession session) {
        return ResponseEntity.ok(service.click(requireLogin(session)));
    }

    @PostMapping("/cashout")
    public ResponseEntity<JewelStateResponse> cashout(HttpSession session) {
        return ResponseEntity.ok(service.cashout(requireLogin(session)));
    }
}