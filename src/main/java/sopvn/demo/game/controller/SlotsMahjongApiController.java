package sopvn.demo.game.controller;

import jakarta.servlet.http.HttpSession;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import sopvn.demo.game.dto.SlotsSpinRequest;
import sopvn.demo.game.dto.SlotsSpinResponse;
import sopvn.demo.game.service.SlotsMahjongService;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/games")
public class SlotsMahjongApiController {

    // These keys are also used in SlotsMahjongService to persist Scatter/FreeSpins state.
    // Keeping them here allows us to restore UI state after a page refresh.
    private static final String FS_REMAIN = "SLOTS_MJ_FS_REMAIN";
    private static final String FS_BET = "SLOTS_MJ_FS_BET";

    private final SlotsMahjongService slotsService;

    public SlotsMahjongApiController(SlotsMahjongService slotsService) {
        this.slotsService = slotsService;
    }

    @PostMapping("/SLOTS_MJ_01/spin")
    public ResponseEntity<SlotsSpinResponse> spin(@RequestBody SlotsSpinRequest req, HttpSession session) {
        long bet = req != null ? req.bet() : 0;
        boolean buyScatter = req != null && req.buyScatter();
        return ResponseEntity.ok(slotsService.spin("SLOTS_MJ_01", bet, buyScatter, session));
    }

    /**
     * Restore current Scatter/FreeSpins state for the logged-in user.
     * Fix: refresh page while in Scatter -> UI thinks Scatter is lost.
     */
    @GetMapping("/SLOTS_MJ_01/state")
    public ResponseEntity<Map<String, Object>> state(HttpSession session) {
        return ResponseEntity.ok(slotsService.state("SLOTS_MJ_01", session));
    }
}