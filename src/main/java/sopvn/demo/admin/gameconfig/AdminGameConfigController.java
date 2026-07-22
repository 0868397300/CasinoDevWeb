package sopvn.demo.admin.gameconfig;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/admin/game-config")
public class AdminGameConfigController {
    private final AdminGameConfigService service;

    public AdminGameConfigController(AdminGameConfigService service) {
        this.service = service;
    }

    @GetMapping("/definitions")
    @ResponseBody
    public Map<String, GameConfigDefinitionCatalog.Definition> definitions() {
        return service.configDefinitions();
    }

    @GetMapping({"", "/"})
    public String dashboard(Model model) {
        common(model, "DASHBOARD");
        model.addAttribute("dashboard", service.dashboard());
        model.addAttribute("activeModule", "GAME");
        model.addAttribute("activeTab", "GAME_CONFIG");
        return "admin/game-config/index";
    }

    @GetMapping("/rule-sets")
    public String ruleSets(@RequestParam(required = false) Long gameId,
                           @RequestParam(required = false) Long editId,
                           @RequestParam(required = false) Long cloneId,
                           Model model) {
        common(model, "RULE_SETS");
        model.addAttribute("selectedGameId", gameId);
        model.addAttribute("ruleSets", service.ruleSets(gameId));
        if (editId != null) model.addAttribute("editRule", service.ruleSet(editId));
        if (cloneId != null) {
            Long newId = service.cloneRuleSet(cloneId);
            model.addAttribute("editRule", service.ruleSet(newId));
            model.addAttribute("success", "Đã sao chép thành phiên bản mới ở trạng thái bản nháp. Bản đang chạy không bị thay đổi.");
        }
        return "admin/game-config/rule-sets";
    }

    @PostMapping("/rule-sets/save")
    public String saveRuleSet(@RequestParam(required = false) Long id,
                              @RequestParam Long gameId,
                              @RequestParam Integer version,
                              @RequestParam String configJson,
                              @RequestParam(required = false) boolean active,
                              @RequestParam(required = false) Long expectedRowVersion,
                              RedirectAttributes ra) {
        try {
            service.saveRuleSet(id, gameId, version, configJson, active, expectedRowVersion);
            ra.addFlashAttribute("success", "Đã lưu luật vận hành. Luật này chưa ảnh hưởng game cho tới khi được lên lịch ở Bước 3.");
        } catch (AdminGameConfigService.ValidationException ex) {
            ra.addFlashAttribute("errors", ex.getErrors());
            ra.addFlashAttribute("oldRule", Map.of(
                    "id", id == null ? "" : id,
                    "game_id", gameId,
                    "version", version,
                    "config_json", configJson,
                    "is_active", active,
                    "row_version", expectedRowVersion == null ? 0L : expectedRowVersion));
        }
        return "redirect:/admin/game-config/rule-sets?gameId=" + gameId;
    }

    @PostMapping("/rule-sets/{id}/toggle")
    public String toggleRule(@PathVariable Long id,
                             @RequestParam boolean active,
                             @RequestParam(required = false) Long gameId,
                             RedirectAttributes ra) {
        try {
            service.toggleRuleSet(id, active);
            ra.addFlashAttribute("success", active
                    ? "Đã cho phép chọn luật này khi tạo lịch áp dụng. Từ đây muốn sửa phải tạo phiên bản mới."
                    : "Đã ngừng cho phép chọn luật này.");
        } catch (AdminGameConfigService.ValidationException ex) {
            ra.addFlashAttribute("errors", ex.getErrors());
        }
        return gameId == null
                ? "redirect:/admin/game-config/rule-sets"
                : "redirect:/admin/game-config/rule-sets?gameId=" + gameId;
    }

    @GetMapping("/odds-profiles")
    public String oddsProfiles(@RequestParam(required = false) Long editId,
                               @RequestParam(required = false) Long cloneId,
                               Model model) {
        common(model, "ODDS_PROFILES");
        model.addAttribute("oddsProfiles", service.oddsProfiles());
        if (editId != null) model.addAttribute("editOdds", service.oddsProfile(editId));
        if (cloneId != null) {
            Long newId = service.cloneOddsProfile(cloneId);
            model.addAttribute("editOdds", service.oddsProfile(newId));
            model.addAttribute("success", "Đã sao chép thành bộ tỷ lệ mới ở trạng thái bản nháp. Bộ đang chạy không bị thay đổi.");
        }
        return "admin/game-config/odds-profiles";
    }

    @PostMapping("/odds-profiles/save")
    public String saveOdds(@RequestParam(required = false) Long id,
                           @RequestParam String gameCode,
                           @RequestParam String code,
                           @RequestParam String name,
                           @RequestParam String paramsJson,
                           @RequestParam(required = false) boolean active,
                           @RequestParam(required = false) Long expectedRowVersion,
                           RedirectAttributes ra) {
        try {
            service.saveOddsProfile(id, gameCode, code, name, paramsJson, active, expectedRowVersion);
            ra.addFlashAttribute("success", "Đã lưu bộ tỷ lệ. Bộ này chưa ảnh hưởng game cho tới khi được lên lịch ở Bước 3.");
        } catch (AdminGameConfigService.ValidationException ex) {
            ra.addFlashAttribute("errors", ex.getErrors());
            ra.addFlashAttribute("oldOdds", Map.of(
                    "id", id == null ? "" : id,
                    "game_code", gameCode,
                    "code", code,
                    "name", name,
                    "params_json", paramsJson,
                    "is_active", active,
                    "row_version", expectedRowVersion == null ? 0L : expectedRowVersion));
        }
        return "redirect:/admin/game-config/odds-profiles";
    }

    @PostMapping("/odds-profiles/{id}/toggle")
    public String toggleOdds(@PathVariable Long id,
                             @RequestParam boolean active,
                             RedirectAttributes ra) {
        try {
            service.toggleOddsProfile(id, active);
            ra.addFlashAttribute("success", active
                    ? "Đã cho phép chọn bộ tỷ lệ này khi tạo lịch áp dụng. Từ đây muốn sửa phải tạo bản mới."
                    : "Đã ngừng cho phép chọn bộ tỷ lệ này.");
        } catch (AdminGameConfigService.ValidationException ex) {
            ra.addFlashAttribute("errors", ex.getErrors());
        }
        return "redirect:/admin/game-config/odds-profiles";
    }

    @GetMapping("/bindings")
    public String bindings(@RequestParam(required = false) Long gameId, Model model) {
        common(model, "BINDINGS");
        model.addAttribute("selectedGameId", gameId);
        List<Map<String, Object>> bindings = service.bindings(gameId);
        long currentOrPendingCount = bindings.stream()
                .filter(b -> "ACTIVE".equalsIgnoreCase(String.valueOf(b.get("status")))
                        || "SCHEDULED".equalsIgnoreCase(String.valueOf(b.get("status"))))
                .count();
        long historyCount = bindings.size() - currentOrPendingCount;
        model.addAttribute("bindings", bindings);
        model.addAttribute("currentOrPendingCount", currentOrPendingCount);
        model.addAttribute("historyCount", historyCount);
        model.addAttribute("rooms", service.roomsByGame(gameId));
        model.addAttribute("ruleOptions", service.activeRuleSetsByGame(gameId));
        model.addAttribute("oddsOptions", service.activeOddsProfiles(gameId));
        return "admin/game-config/bindings";
    }

    @PostMapping("/bindings/save")
    public String saveBinding(@RequestParam Long gameId,
                              @RequestParam(required = false) Long roomId,
                              @RequestParam Long ruleSetId,
                              @RequestParam Long oddsProfileId,
                              @RequestParam(defaultValue = "NEXT_ROUND") String applyMode,
                              @RequestParam(required = false) String scheduledAt,
                              @RequestParam String reason,
                              @RequestParam(required = false) boolean confirmed,
                              RedirectAttributes ra) {
        try {
            service.scheduleBinding(gameId, roomId, ruleSetId, oddsProfileId,
                    applyMode, scheduledAt, reason, confirmed);
            ra.addFlashAttribute("success", "Đã tạo lịch áp dụng. Ván đang chạy vẫn giữ nguyên; backend chỉ kích hoạt cấu hình khi mở ván mới.");
        } catch (AdminGameConfigService.ValidationException ex) {
            ra.addFlashAttribute("errors", ex.getErrors());
        }
        return "redirect:/admin/game-config/bindings?gameId=" + gameId;
    }

    @PostMapping("/bindings/{id}/cancel")
    public String cancelBinding(@PathVariable Long id,
                                @RequestParam Long gameId,
                                @RequestParam(required = false) String cancelReason,
                                RedirectAttributes ra) {
        try {
            service.cancelScheduledBinding(id, cancelReason);
            ra.addFlashAttribute("success", "Đã hủy cấu hình chờ. Cấu hình đang chạy không bị ảnh hưởng.");
        } catch (AdminGameConfigService.ValidationException ex) {
            ra.addFlashAttribute("errors", ex.getErrors());
        }
        return "redirect:/admin/game-config/bindings?gameId=" + gameId;
    }

    private void common(Model model, String tab) {
        model.addAttribute("activeModule", "GAME");
        model.addAttribute("activeTab", "GAME_CONFIG_" + tab);
        model.addAttribute("configTab", tab);
        model.addAttribute("games", service.games());
    }
}
