package sopvn.demo.game.controller;

import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import sopvn.demo.auth.session.AuthSession;
import sopvn.demo.game.dto.qc.QcSpinRequest;
import sopvn.demo.game.dto.qc.QcSpinResponse;
import sopvn.demo.game.dto.qc.QcSettleRequest;
import sopvn.demo.game.service.QuyetChienRngService;
import sopvn.demo.game.service.QuyetChienSettlementService;

import java.util.Map;

@RestController
@RequestMapping("/api/games/QC_01")
public class QuyetChienApiController {

    private final QuyetChienRngService svc;
    private final QuyetChienSettlementService settleSvc;

    public QuyetChienApiController(QuyetChienRngService svc, QuyetChienSettlementService settleSvc) {
        this.svc = svc;
        this.settleSvc = settleSvc;
    }

    private static void requireLogin(HttpSession session) {
        if (AuthSession.getUserId(session) == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please login to play");
        }
    }

    @PostMapping("/spin")
    public ResponseEntity<QcSpinResponse> spin(@RequestBody QcSpinRequest req, HttpSession session) {
        requireLogin(session);
        return ResponseEntity.ok(svc.spin(req, session));
    }

    @GetMapping("/state")
    public ResponseEntity<Map<String, Object>> state(HttpSession session) {
        requireLogin(session);
        return ResponseEntity.ok(svc.state(session));
    }

    /**
     * Client-side settle: update wallet + audit bet/round in SQL.
     * The client performs RNG/visuals; the server guarantees wallet consistency.
     */
    @PostMapping("/settle")
    public ResponseEntity<Map<String, Object>> settle(@RequestBody QcSettleRequest req, HttpSession session) {
        requireLogin(session);
        try {
            var r = settleSvc.settle(req, session);
            return ResponseEntity.ok(Map.of(
                    "roundId", r.roundId(),
                    "betId", r.betId(),
                    "bet", r.bet(),
                    "debit", r.debit(),
                    "credit", r.credit(),
                    "balanceAfter", r.balanceAfter()
            ));
        } catch (Exception e) {
            // Keep API response clean for the UI
            throw (e instanceof ResponseStatusException rse)
                    ? rse
                    : new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage(), e);
        }
    }
}
