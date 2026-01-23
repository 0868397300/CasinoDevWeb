package sopvn.demo.game.controller;

import jakarta.servlet.http.HttpSession;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import sopvn.demo.game.dto.SlotsSpinRequest;
import sopvn.demo.game.dto.SlotsSpinResponse;
import sopvn.demo.game.service.SlotsMahjongService;

@RestController
@RequestMapping("/api/games")
public class SlotsMahjongApiController {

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
}
