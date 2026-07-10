package sopvn.demo.promo.controller;

import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import sopvn.demo.auth.session.AuthSession;
import sopvn.demo.promo.service.PromotionPageService;

@Controller
public class PromotionController {

    private final PromotionPageService promotionPageService;

    public PromotionController(PromotionPageService promotionPageService) {
        this.promotionPageService = promotionPageService;
    }

    @GetMapping("/promotions")
    public String promotions(Model model) {
        model.addAttribute("pageTitle", "Trung tâm khuyến mãi");
        model.addAttribute("contentTemplate", "client/pages/promotions");
        model.addAttribute("contentFragment", "content");
        model.addAttribute("promoCards", promotionPageService.getActivePromotionCards());
        model.addAttribute("depositPackages", promotionPageService.getActiveDepositPackages());

        return "client/layout";
    }

    @GetMapping("/promotions/{code}")
    public String promotionDetail(@PathVariable String code,
                                  HttpSession session,
                                  Model model) {
        Long userId = AuthSession.getUserId(session);

        model.addAttribute("pageTitle", "Chi tiết khuyến mãi");
        model.addAttribute("contentTemplate", "client/pages/promotion-detail");
        model.addAttribute("contentFragment", "content");
        model.addAttribute("promo", promotionPageService.getPromotionDetail(code, userId));
        model.addAttribute("promoCards", promotionPageService.getActivePromotionCards());
        model.addAttribute("depositPackages", promotionPageService.getActiveDepositPackages());

        return "client/layout";
    }
}