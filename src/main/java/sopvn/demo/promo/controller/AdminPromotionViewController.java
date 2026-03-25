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
import sopvn.demo.promo.dto.PromotionPreviewDto;
import sopvn.demo.promo.dto.PromotionRuleDto;
import sopvn.demo.promo.service.AdminPromotionService;

import java.time.LocalDateTime;
import java.util.List;

@Controller
@RequestMapping("/admin/promotions")
public class AdminPromotionViewController {

    @Autowired private AdminPromotionService promoService;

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

    /**
     * FIX: enctype multipart/form-data → nhận MultipartFile thay vì URL string.
     * FIX: Validate tên trùng, dates, và auto-set isActive.
     */
    @PostMapping("/create")
    public String createPromotion(@RequestParam String code,
                                  @RequestParam String name,
                                  @RequestParam(required = false) String description,
                                  @RequestParam(required = false) MultipartFile thumbnailFile,
                                  @RequestParam(required = false) MultipartFile bannerFile,
                                  @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startAt,
                                  @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endAt,
                                  RedirectAttributes ra) {
        try {
            promoService.createPromotion(code, name, description, thumbnailFile, bannerFile, startAt, endAt);
            ra.addFlashAttribute("successMessage", "Tạo khuyến mãi '" + name + "' thành công!");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "Lỗi: " + e.getMessage());
        }
        return "redirect:/admin/promotions";
    }

    @PostMapping("/{id}/update")
    public String updatePromotion(@PathVariable Long id,
                                  @RequestParam String name,
                                  @RequestParam(required = false) String description,
                                  @RequestParam(required = false) MultipartFile thumbnailFile,
                                  @RequestParam(required = false) MultipartFile bannerFile,
                                  @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startAt,
                                  @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endAt,
                                  RedirectAttributes ra) {
        try {
            promoService.updatePromotion(id, name, description, thumbnailFile, bannerFile, startAt, endAt);
            ra.addFlashAttribute("successMessage", "Cập nhật khuyến mãi thành công!");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "Lỗi: " + e.getMessage());
        }
        return "redirect:/admin/promotions";
    }

    @PostMapping("/{id}/toggle")
    public String togglePromotion(@PathVariable Long id, RedirectAttributes ra) {
        try {
            promoService.togglePromotion(id);
            ra.addFlashAttribute("successMessage", "Đã thay đổi trạng thái.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "Lỗi: " + e.getMessage());
        }
        return "redirect:/admin/promotions";
    }

    /**
     * Xóa promotion + toàn bộ rules và claims liên quan.
     * Chỉ cho xóa nếu không có claims đang LOCKED wagering (đang áp dụng cho user).
     */
    @PostMapping("/{id}/delete")
    public String deletePromotion(@PathVariable Long id, RedirectAttributes ra) {
        try {
            promoService.deletePromotion(id);
            ra.addFlashAttribute("successMessage", "Đã xóa khuyến mãi thành công!");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "Lỗi: " + e.getMessage());
        }
        return "redirect:/admin/promotions";
    }

    // ── 3. PROMOTION RULES ──────────────────────────────────────────────────

    /**
     * FIX: Trả PromotionRuleDto thay vì entity để tránh Jackson serialize
     * lazy field `promotion` → LazyInitializationException / infinite recursion.
     */
    @GetMapping("/{promotionId}/rules-data")
    @ResponseBody
    public List<PromotionRuleDto> getRulesData(@PathVariable Long promotionId) {
        return promoService.getRulesDtoByPromotion(promotionId);
    }

    /**
     * Preview data — admin xem promo sẽ trông như thế nào ở client.
     * Trả về PromotionPreviewDto kể cả promo đang TẮT.
     */
    @GetMapping("/{id}/preview-data")
    @ResponseBody
    public PromotionPreviewDto getPreviewData(@PathVariable Long id) {
        return promoService.getPreviewData(id);
    }

    @PostMapping("/{promotionId}/rules/add")
    public String addRule(@PathVariable Long promotionId,
                          @RequestParam String ruleType,
                          @RequestParam String paramsJson,
                          @RequestParam(defaultValue = "1") int maxClaimsPerUser,
                          RedirectAttributes ra) {
        try {
            promoService.saveRule(promotionId, ruleType, paramsJson, maxClaimsPerUser);
            ra.addFlashAttribute("successMessage", "Thêm rule thành công!");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "Lỗi: " + e.getMessage());
        }
        return "redirect:/admin/promotions";
    }

    @PostMapping("/rules/{ruleId}/delete")
    public String deleteRule(@PathVariable Long ruleId, RedirectAttributes ra) {
        try {
            promoService.deleteRule(ruleId);
            ra.addFlashAttribute("successMessage", "Đã xóa rule.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "Lỗi: " + e.getMessage());
        }
        return "redirect:/admin/promotions";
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
        return "admin/promo/admin-promotion-claims";
    }

    // ── 5. VIP ──────────────────────────────────────────────────────────────

    @GetMapping("/vip")
    public String viewVip(Model model,
                          @RequestParam(required = false) String keyword,
                          @RequestParam(required = false) Long tierId,
                          @RequestParam(defaultValue = "0") int page,
                          @RequestParam(defaultValue = "20") int size) {
        model.addAttribute("vipTiers", promoService.getAllVipTiers());
        model.addAttribute("userVipPage", promoService.getUserVipList(keyword, tierId,
                PageRequest.of(page, size, Sort.by("vipPoints").descending())));
        model.addAttribute("keyword", keyword);
        model.addAttribute("tierId", tierId);
        model.addAttribute("activeModule", "PROMOTION");
        model.addAttribute("activeTab", "PROMO_VIP");
        return "admin/promo/admin-vip-tiers";
    }

    @PostMapping("/vip/{id}/update")
    public String updateVipTier(@PathVariable Long id, @RequestParam String name,
                                @RequestParam Long minPoints, @RequestParam String benefitsJson,
                                RedirectAttributes ra) {
        try {
            promoService.updateVipTier(id, name, minPoints, benefitsJson);
            ra.addFlashAttribute("successMessage", "Cập nhật VIP Tier thành công!");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "Lỗi: " + e.getMessage());
        }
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
                                @RequestParam(required = false) String thumbnailUrl,
                                @RequestParam(required = false) String bannerUrl,
                                RedirectAttributes ra) {
        try {
            promoService.createMission(code, name, period, targetJson, rewardChip, thumbnailUrl, bannerUrl);
            ra.addFlashAttribute("successMessage", "Tạo nhiệm vụ '" + name + "' thành công!");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "Lỗi: " + e.getMessage());
        }
        return "redirect:/admin/promotions/missions";
    }

    @PostMapping("/missions/{id}/update")
    public String updateMission(@PathVariable Long id, @RequestParam String name,
                                @RequestParam String period, @RequestParam String targetJson,
                                @RequestParam Long rewardChip,
                                @RequestParam(required = false) String thumbnailUrl,
                                @RequestParam(required = false) String bannerUrl,
                                RedirectAttributes ra) {
        try {
            promoService.updateMission(id, name, period, targetJson, rewardChip, thumbnailUrl, bannerUrl);
            ra.addFlashAttribute("successMessage", "Cập nhật nhiệm vụ thành công!");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "Lỗi: " + e.getMessage());
        }
        return "redirect:/admin/promotions/missions";
    }

    @PostMapping("/missions/{id}/toggle")
    public String toggleMission(@PathVariable Long id, RedirectAttributes ra) {
        try {
            promoService.toggleMission(id);
            ra.addFlashAttribute("successMessage", "Đã thay đổi trạng thái nhiệm vụ.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "Lỗi: " + e.getMessage());
        }
        return "redirect:/admin/promotions/missions";
    }
}