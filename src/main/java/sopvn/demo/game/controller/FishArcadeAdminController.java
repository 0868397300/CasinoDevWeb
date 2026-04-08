package sopvn.demo.game.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import sopvn.demo.game.service.FishArcadeAdminService;

import java.util.Map;

@Controller
@RequestMapping("/admin/fish-arcade")
public class FishArcadeAdminController {

    private final FishArcadeAdminService adminService;

    public FishArcadeAdminController(FishArcadeAdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping
    public String page() {
        return "admin/game/fishArcadeAdmin";
    }

    @GetMapping("/api/overview")
    @ResponseBody
    public ResponseEntity<?> overview() {
        return ResponseEntity.ok(adminService.overview());
    }

    @PostMapping("/api/room")
    @ResponseBody
    public ResponseEntity<?> saveRoom(@RequestBody Map<String, Object> body) {
        return ResponseEntity.ok(adminService.saveRoom(body));
    }

    @PostMapping("/api/event")
    @ResponseBody
    public ResponseEntity<?> saveEvent(@RequestBody Map<String, Object> body) {
        return ResponseEntity.ok(adminService.saveEvent(body));
    }

    @PostMapping("/api/reward")
    @ResponseBody
    public ResponseEntity<?> saveReward(@RequestBody Map<String, Object> body) {
        return ResponseEntity.ok(adminService.saveReward(body));
    }

    @PostMapping("/api/item")
    @ResponseBody
    public ResponseEntity<?> saveItem(@RequestBody Map<String, Object> body) {
        return ResponseEntity.ok(adminService.saveItem(body));
    }
}
