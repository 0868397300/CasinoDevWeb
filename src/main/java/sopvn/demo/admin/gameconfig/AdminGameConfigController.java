package sopvn.demo.admin.gameconfig;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Map;

@Controller
@RequestMapping("/admin/game-config")
public class AdminGameConfigController {
    private final AdminGameConfigService service;

    public AdminGameConfigController(AdminGameConfigService service) {
        this.service = service;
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
            model.addAttribute("success", "Đã nhân bản ruleset thành bản nháp version mới. Hãy kiểm tra rồi lưu/kích hoạt.");
        }
        return "admin/game-config/rule-sets";
    }

    @PostMapping("/rule-sets/save")
    public String saveRuleSet(@RequestParam(required = false) Long id,
                              @RequestParam Long gameId,
                              @RequestParam Integer version,
                              @RequestParam String configJson,
                              @RequestParam(required = false) boolean active,
                              @RequestParam(required = false) boolean allowDirectEdit,
                              RedirectAttributes ra) {
        try {
            service.saveRuleSet(id, gameId, version, configJson, active, allowDirectEdit);
            ra.addFlashAttribute("success", "Đã lưu ruleset thành công. Nếu muốn áp dụng cho game/phòng, hãy qua tab Gán cấu hình.");
        } catch (AdminGameConfigService.ValidationException ex) {
            ra.addFlashAttribute("errors", ex.getErrors());
            ra.addFlashAttribute("oldRule", Map.of("id", id == null ? "" : id, "game_id", gameId, "version", version, "config_json", configJson, "is_active", active));
        }
        return "redirect:/admin/game-config/rule-sets?gameId=" + gameId;
    }

    @PostMapping("/rule-sets/{id}/toggle")
    public String toggleRule(@PathVariable Long id, @RequestParam boolean active, RedirectAttributes ra) {
        service.toggleRuleSet(id, active);
        ra.addFlashAttribute("success", active ? "Đã kích hoạt ruleset." : "Đã tắt ruleset.");
        return "redirect:/admin/game-config/rule-sets";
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
            model.addAttribute("success", "Đã nhân bản odds profile thành bản nháp. Hãy đổi code/tỉ lệ rồi lưu.");
        }
        return "admin/game-config/odds-profiles";
    }

    @PostMapping("/odds-profiles/save")
    public String saveOdds(@RequestParam(required = false) Long id,
                           @RequestParam String code,
                           @RequestParam String name,
                           @RequestParam String paramsJson,
                           @RequestParam(required = false) boolean active,
                           @RequestParam(required = false) boolean allowDirectEdit,
                           RedirectAttributes ra) {
        try {
            service.saveOddsProfile(id, code, name, paramsJson, active, allowDirectEdit);
            ra.addFlashAttribute("success", "Đã lưu odds profile thành công. Hãy qua tab Gán cấu hình nếu muốn áp dụng cho phòng/game.");
        } catch (AdminGameConfigService.ValidationException ex) {
            ra.addFlashAttribute("errors", ex.getErrors());
            ra.addFlashAttribute("oldOdds", Map.of("id", id == null ? "" : id, "code", code, "name", name, "params_json", paramsJson, "is_active", active));
        }
        return "redirect:/admin/game-config/odds-profiles";
    }

    @PostMapping("/odds-profiles/{id}/toggle")
    public String toggleOdds(@PathVariable Long id, @RequestParam boolean active, RedirectAttributes ra) {
        service.toggleOddsProfile(id, active);
        ra.addFlashAttribute("success", active ? "Đã kích hoạt odds profile." : "Đã tắt odds profile.");
        return "redirect:/admin/game-config/odds-profiles";
    }

    @GetMapping("/bindings")
    public String bindings(@RequestParam(required = false) Long gameId, Model model) {
        common(model, "BINDINGS");
        model.addAttribute("selectedGameId", gameId);
        model.addAttribute("bindings", service.bindings(gameId));
        model.addAttribute("rooms", service.roomsByGame(gameId));
        model.addAttribute("ruleOptions", service.activeRuleSetsByGame(gameId));
        model.addAttribute("oddsOptions", service.activeOddsProfiles());
        return "admin/game-config/bindings";
    }

    @PostMapping("/bindings/save")
    public String saveBinding(@RequestParam Long gameId,
                              @RequestParam(required = false) Long roomId,
                              @RequestParam Long ruleSetId,
                              @RequestParam(required = false) Long oddsProfileId,
                              @RequestParam(defaultValue = "NEXT_ROUND") String applyMode,
                              @RequestParam String reason,
                              RedirectAttributes ra) {
        try {
            service.saveBinding(gameId, roomId, ruleSetId, oddsProfileId, applyMode, reason);
            ra.addFlashAttribute("success", "Đã gán cấu hình thành công. Khuyến nghị áp dụng từ ván tiếp theo để tránh sai payout giữa ván.");
        } catch (AdminGameConfigService.ValidationException ex) {
            ra.addFlashAttribute("errors", ex.getErrors());
        }
        return "redirect:/admin/game-config/bindings?gameId=" + gameId;
    }

    private void common(Model model, String tab) {
        model.addAttribute("activeModule", "GAME_CONFIG");
        model.addAttribute("activeTab", "GAME_CONFIG_" + tab);
        model.addAttribute("configTab", tab);
        model.addAttribute("games", service.games());
    }
}
