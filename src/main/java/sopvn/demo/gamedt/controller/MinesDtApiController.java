package sopvn.demo.gamedt.controller;

import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import sopvn.demo.auth.session.AuthSession;
import sopvn.demo.gamedt.dto.mines.MinesOpenRequest;
import sopvn.demo.gamedt.dto.mines.MinesStartRequest;
import sopvn.demo.gamedt.dto.mines.MinesStateResponse;
import sopvn.demo.gamedt.service.MinesDtService;

@RestController
@RequestMapping("/api/gamedt/mines")
public class MinesDtApiController {

    private final MinesDtService service;

    public MinesDtApiController(MinesDtService service) {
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
    public ResponseEntity<MinesStateResponse> state(HttpSession session) {
        return ResponseEntity.ok(service.state(requireLogin(session)));
    }

    @PostMapping("/start")
    public ResponseEntity<MinesStateResponse> start(@RequestBody MinesStartRequest request, HttpSession session) {
        return ResponseEntity.ok(service.start(requireLogin(session), request));
    }

    @PostMapping("/open")
    public ResponseEntity<MinesStateResponse> open(@RequestBody MinesOpenRequest request, HttpSession session) {
        return ResponseEntity.ok(service.open(requireLogin(session), request));
    }

    @PostMapping("/cashout")
    public ResponseEntity<MinesStateResponse> cashout(HttpSession session) {
        return ResponseEntity.ok(service.cashout(requireLogin(session)));
    }
}