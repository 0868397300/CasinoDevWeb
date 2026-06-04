package sopvn.demo.promo.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import sopvn.demo.promo.dto.MissionProgressDto;
import sopvn.demo.promo.dto.PromotionPreviewDto;
import sopvn.demo.promo.dto.PromotionRuleDto;
import sopvn.demo.promo.service.AdminPromotionService;

import sopvn.demo.game.repository.GameAdminRepository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/admin/promotions")
public class AdminPromotionViewController {

    @Autowired private AdminPromotionService promoService;
    @Autowired private GameAdminRepository gameAdminRepository;

    // ── 1. PROMOTIONS LIST ──────────────────────────────────────────────────

    @GetMapping
    public String viewPromotions(Model model,
                                 @RequestParam(required = false) String keyword,
                                 @RequestParam(required = false) Boolean isActive,
                                 @RequestParam(defaultValue = "0") int page,
                                 @RequestParam(defaultValue = "15") int size) {
        model.addAttribute("promotionPage", promoService.getPromotions(keyword, isActive,
                PageRequest.of(page, size, Sort.by("startAt").descending())));
        model.addAttribute("stats", promoService.getPromotionStats());
        model.addAttribute("keyword", keyword);
        model.addAttribute("isActive", isActive);
        model.addAttribute("activeModule", "PROMOTION");
        model.addAttribute("activeTab", "PROMO_LIST");
        return "admin/promo/admin-promotion-list";
    }

    // ── 2. PROMOTION CRUD ───────────────────────────────────────────────────

    @PostMapping("/create")
    public String createPromotion(@RequestParam String code, @RequestParam String name,
                                  @RequestParam(required = false) String description,
                                  @RequestParam(required = false) MultipartFile thumbnailFile,
                                  @RequestParam(required = false) MultipartFile bannerFile,
                                  @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startAt,
                                  @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endAt,
                                  RedirectAttributes ra) {
        try {
            promoService.createPromotion(code, name, description, thumbnailFile, bannerFile, startAt, endAt);
            ra.addFlashAttribute("successMessage", "Promotion '" + name + "' created successfully!");
        } catch (Exception e) { ra.addFlashAttribute("errorMessage", "Error: " + e.getMessage()); }
        return "redirect:/admin/promotions";
    }

    @PostMapping("/{id}/update")
    public String updatePromotion(@PathVariable Long id, @RequestParam String name,
                                  @RequestParam(required = false) String description,
                                  @RequestParam(required = false) MultipartFile thumbnailFile,
                                  @RequestParam(required = false) MultipartFile bannerFile,
                                  @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startAt,
                                  @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endAt,
                                  RedirectAttributes ra) {
        try {
            promoService.updatePromotion(id, name, description, thumbnailFile, bannerFile, startAt, endAt);
            ra.addFlashAttribute("successMessage", "Promotion updated successfully!");
        } catch (Exception e) { ra.addFlashAttribute("errorMessage", "Error: " + e.getMessage()); }
        return "redirect:/admin/promotions";
    }

    @PostMapping("/{id}/toggle")
    public String togglePromotion(@PathVariable Long id, RedirectAttributes ra) {
        try { promoService.togglePromotion(id); ra.addFlashAttribute("successMessage", "Promotion status updated successfully."); }
        catch (Exception e) { ra.addFlashAttribute("errorMessage", "Error: " + e.getMessage()); }
        return "redirect:/admin/promotions";
    }

    @PostMapping("/{id}/delete")
    public String deletePromotion(@PathVariable Long id, RedirectAttributes ra) {
        try { promoService.deletePromotion(id); ra.addFlashAttribute("successMessage", "Promotion deleted successfully!"); }
        catch (Exception e) { ra.addFlashAttribute("errorMessage", "Error: " + e.getMessage()); }
        return "redirect:/admin/promotions";
    }

    // ── 3. PROMOTION RULES ──────────────────────────────────────────────────

    @GetMapping("/{promotionId}/rules-data")
    @ResponseBody
    public List<PromotionRuleDto> getRulesData(@PathVariable Long promotionId) {
        return promoService.getRulesDtoByPromotion(promotionId);
    }

    @GetMapping("/{id}/preview-data")
    @ResponseBody
    public PromotionPreviewDto getPreviewData(@PathVariable Long id) {
        return promoService.getPreviewData(id);
    }

    @PostMapping("/{promotionId}/rules/add")
    public String addRule(@PathVariable Long promotionId, @RequestParam String ruleType,
                          @RequestParam String paramsJson,
                          @RequestParam(defaultValue = "1") int maxClaimsPerUser,
                          RedirectAttributes ra) {
        try { promoService.saveRule(promotionId, ruleType, paramsJson, maxClaimsPerUser); ra.addFlashAttribute("successMessage", "Wagering rule added successfully!"); }
        catch (Exception e) { ra.addFlashAttribute("errorMessage", "Error: " + e.getMessage()); }
        return "redirect:/admin/promotions";
    }

    @PostMapping("/rules/{ruleId}/delete")
    public String deleteRule(@PathVariable Long ruleId, RedirectAttributes ra) {
        try { promoService.deleteRule(ruleId); ra.addFlashAttribute("successMessage", "Wagering rule deleted successfully."); }
        catch (Exception e) { ra.addFlashAttribute("errorMessage", "Error: " + e.getMessage()); }
        return "redirect:/admin/promotions";
    }

    /**
     * Lookup promo code — admin nhập code để kiểm tra trạng thái trước khi xử lý.
     * Dùng trong modal rules khi rule_type = PROMO_CODE.
     */
    @GetMapping("/promo-code-lookup")
    @ResponseBody
    public Map<String, Object> lookupPromoCode(@RequestParam String code) {
        return promoService.lookupPromoCode(code);
    }

    // ── 4. CLAIMS ───────────────────────────────────────────────────────────

    @GetMapping("/claims")
    public String viewClaims(Model model,
                             @RequestParam(required = false) String keyword,
                             @RequestParam(required = false) Long promotionId,
                             @RequestParam(required = false) String wageringStatus,
                             @RequestParam(defaultValue = "0") int page,
                             @RequestParam(defaultValue = "20") int size) {
        model.addAttribute("claimPage", promoService.getClaims(keyword, promotionId, wageringStatus,
                PageRequest.of(page, size, Sort.by("claimAt").descending())));
        model.addAttribute("claimStats", promoService.getClaimStats());
        model.addAttribute("promotionList", promoService.getPromotions(null, null,
                PageRequest.of(0, 200, Sort.by("name").ascending())).getContent());
        model.addAttribute("keyword", keyword);
        model.addAttribute("promotionId", promotionId);
        model.addAttribute("wageringStatus", wageringStatus);
        model.addAttribute("activeModule", "PROMOTION");
        model.addAttribute("activeTab", "PROMO_CLAIMS");
        model.addAttribute("topClaimers", promoService.getTopClaimers());
        return "admin/promo/admin-promotion-claims";
    }
    @PostMapping("/claims/{id}/force-complete")
    public String forceCompleteClaim(@PathVariable Long id, RedirectAttributes ra) {
        try {
            promoService.forceCompleteWagering(id);
            ra.addFlashAttribute("successMessage", "Force completed wagering requirement for claim #" + id);
        } catch (Exception e) { ra.addFlashAttribute("errorMessage", "Error: " + e.getMessage()); }
        return "redirect:/admin/promotions/claims";
    }

    @PostMapping("/claims/{id}/cancel")
    public String cancelClaim(@PathVariable Long id, RedirectAttributes ra) {
        try {
            promoService.cancelClaim(id);
            ra.addFlashAttribute("successMessage", "Cancelled promotion claim #" + id + " and refunded chips.");
        } catch (Exception e) { ra.addFlashAttribute("errorMessage", "Error: " + e.getMessage()); }
        return "redirect:/admin/promotions/claims";
    }

    // ── 5. VIP ──────────────────────────────────────────────────────────────

    @GetMapping("/vip")
    public String viewVip(Model model,
                          @RequestParam(required = false) String keyword,
                          @RequestParam(required = false) List<Long> tierIds,
                          @RequestParam(required = false) Long minPts,
                          @RequestParam(required = false) Long maxPts,
                          @RequestParam(defaultValue = "0") int page,
                          @RequestParam(defaultValue = "20") int size) {
        model.addAttribute("vipTiers", promoService.getAllVipTiers());
        model.addAttribute("userVipPage", promoService.getUserVipList(keyword, tierIds, minPts, maxPts,
                PageRequest.of(page, size, Sort.by("vipPoints").descending())));
        model.addAttribute("vipStats", promoService.getUserVipStats());
        model.addAttribute("keyword", keyword);
        model.addAttribute("tierIds", tierIds != null ? tierIds : new ArrayList<>());
        model.addAttribute("minPts", minPts);
        model.addAttribute("maxPts", maxPts);
        model.addAttribute("activeModule", "PROMOTION");
        model.addAttribute("activeTab", "PROMO_VIP");
        return "admin/promo/admin-vip-tiers";
    }

    @PostMapping("/vip/{id}/update")
    public String updateVipTier(@PathVariable Long id, @RequestParam String name,
                                @RequestParam Long minPoints, @RequestParam String benefitsJson,
                                RedirectAttributes ra) {
        try { promoService.updateVipTier(id, name, minPoints, benefitsJson); ra.addFlashAttribute("successMessage", "VIP Tier updated successfully!"); }
        catch (Exception e) { ra.addFlashAttribute("errorMessage", "Error: " + e.getMessage()); }
        return "redirect:/admin/promotions/vip";
    }

    @PostMapping("/vip/create")
    public String createVipTier(@RequestParam String code, @RequestParam String name,
                                @RequestParam Long minPoints, @RequestParam String benefitsJson,
                                RedirectAttributes ra) {
        try { promoService.createVipTier(code, name, minPoints, benefitsJson); ra.addFlashAttribute("successMessage", "VIP Tier created successfully!"); }
        catch (Exception e) { ra.addFlashAttribute("errorMessage", "Error: " + e.getMessage()); }
        return "redirect:/admin/promotions/vip";
    }

    @PostMapping("/vip/{id}/delete")
    public String deleteVipTier(@PathVariable Long id, RedirectAttributes ra) {
        try { promoService.deleteVipTier(id); ra.addFlashAttribute("successMessage", "VIP Tier deleted successfully!"); }
        catch (Exception e) { ra.addFlashAttribute("errorMessage", "Error: " + e.getMessage()); }
        return "redirect:/admin/promotions/vip";
    }

    // ── 6. MISSIONS ─────────────────────────────────────────────────────────

    @GetMapping("/missions")
    public String viewMissions(Model model,
                               @RequestParam(required = false) String keyword,
                               @RequestParam(required = false) String period,
                               @RequestParam(required = false) Boolean isActive,
                               @RequestParam(defaultValue = "0") int page,
                               @RequestParam(defaultValue = "15") int size) {
        model.addAttribute("missionPage", promoService.getMissions(keyword, period, isActive,
                PageRequest.of(page, size, Sort.by("id").descending())));
        model.addAttribute("missionStats", promoService.getMissionStats());
        model.addAttribute("globalProgressStats", promoService.getGlobalMissionProgressStats());
        model.addAttribute("games", gameAdminRepository.findAll(Sort.by("name").ascending()));
        model.addAttribute("keyword", keyword);
        model.addAttribute("period", period);
        model.addAttribute("isActive", isActive);
        model.addAttribute("activeModule", "PROMOTION");
        model.addAttribute("activeTab", "PROMO_MISSIONS");
        return "admin/promo/admin-missions";
    }

    @PostMapping("/missions/create")
    public String createMission(@RequestParam String code, @RequestParam String name,
                                @RequestParam String period, @RequestParam String targetJson,
                                @RequestParam Long rewardChip,
                                @RequestParam(required = false) MultipartFile thumbnailFile,
                                @RequestParam(required = false) MultipartFile bannerFile,
                                RedirectAttributes ra) {
        try { promoService.createMission(code, name, period, targetJson, rewardChip, thumbnailFile, bannerFile); ra.addFlashAttribute("successMessage", "Mission '" + name + "' created successfully!"); }
        catch (Exception e) { ra.addFlashAttribute("errorMessage", "Error: " + e.getMessage()); }
        return "redirect:/admin/promotions/missions";
    }

    @PostMapping("/missions/{id}/update")
    public String updateMission(@PathVariable Long id, @RequestParam String name,
                                @RequestParam String period, @RequestParam String targetJson,
                                @RequestParam Long rewardChip,
                                @RequestParam(required = false) MultipartFile thumbnailFile,
                                @RequestParam(required = false) MultipartFile bannerFile,
                                RedirectAttributes ra) {
        try { promoService.updateMission(id, name, period, targetJson, rewardChip, thumbnailFile, bannerFile); ra.addFlashAttribute("successMessage", "Mission updated successfully!"); }
        catch (Exception e) { ra.addFlashAttribute("errorMessage", "Error: " + e.getMessage()); }
        return "redirect:/admin/promotions/missions";
    }

    @PostMapping("/missions/{id}/toggle")
    public String toggleMission(@PathVariable Long id, RedirectAttributes ra) {
        try { promoService.toggleMission(id); ra.addFlashAttribute("successMessage", "Mission status toggled successfully."); }
        catch (Exception e) { ra.addFlashAttribute("errorMessage", "Error: " + e.getMessage()); }
        return "redirect:/admin/promotions/missions";
    }

    @PostMapping("/missions/{id}/delete")
    public String deleteMission(@PathVariable Long id, RedirectAttributes ra) {
        try { promoService.deleteMission(id); ra.addFlashAttribute("successMessage", "Mission deleted successfully!"); }
        catch (Exception e) { ra.addFlashAttribute("errorMessage", "Error: " + e.getMessage()); }
        return "redirect:/admin/promotions/missions";
    }

    /**
     * REST endpoint — trả JSON danh sách tiến độ của 1 mission.
     * Dùng trong progress modal (fetch từ JS, không reload page).
     *
     * @param statusFilter null/"" = tất cả, "IN_PROGRESS"/"COMPLETED"/"CLAIMED"
     */
    @GetMapping("/missions/{id}/progress-data")
    @ResponseBody
    public Map<String, Object> getMissionProgressData(
            @PathVariable Long id,
            @RequestParam(required = false) String statusFilter,
            @RequestParam(required = false) String keyword) {
        Map<String, Object> result = new java.util.LinkedHashMap<>();
        result.put("progress", promoService.getMissionProgress(id, statusFilter, keyword));
        result.put("stats",    promoService.getMissionProgressStats(id));
        return result;
    }

    @PostMapping("/missions/progress/{progressId}/force-complete")
    @ResponseBody
    public Map<String, Object> forceCompleteMissionProgress(@PathVariable Long progressId) {
        promoService.forceCompleteMissionProgress(progressId);
        Map<String, Object> result = new java.util.LinkedHashMap<>();
        result.put("success", true);
        return result;
    }
}