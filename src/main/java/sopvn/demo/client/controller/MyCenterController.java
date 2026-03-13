package sopvn.demo.client.controller;

import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import sopvn.demo.auth.session.AuthSession;
import sopvn.demo.client.service.BetHistoryService;
import sopvn.demo.client.service.MyCenterService;
import sopvn.demo.client.service.VipCenterService;
import sopvn.demo.promo.service.PromotionPageService;

@Controller
public class MyCenterController {

    private final MyCenterService myCenterService;
    private final BetHistoryService betHistoryService;
    private final VipCenterService vipCenterService;
    private final PromotionPageService promotionPageService;

    public MyCenterController(MyCenterService myCenterService,
                              BetHistoryService betHistoryService,
                              VipCenterService vipCenterService,
                              PromotionPageService promotionPageService) {
        this.myCenterService = myCenterService;
        this.betHistoryService = betHistoryService;
        this.vipCenterService = vipCenterService;
        this.promotionPageService = promotionPageService;
    }

    @GetMapping("/me/center")
    public String myCenter(HttpSession session, Model model) {
        Long uid = AuthSession.getUserId(session);
        if (uid == null) {
            return "redirect:/auth/login";
        }

        model.addAttribute("pageTitle", "Trung Tâm Của Tôi");
        model.addAttribute("contentTemplate", "client/pages/me-center");
        model.addAttribute("contentFragment", "content");
        model.addAttribute("mcSection", "account");
        model.addAttribute("mc", myCenterService.build(uid));
        return "client/layout";
    }

    @GetMapping("/me/deposit")
    public String deposit(HttpSession session, Model model) {
        return render(session, model, "deposit");
    }

    @GetMapping("/me/withdraw")
    public String withdraw(HttpSession session, Model model) {
        return render(session, model, "withdraw");
    }

    @GetMapping("/me/bets")
    public String bets(HttpSession session,
                       Model model,
                       @RequestParam(name = "cat", required = false) String cat,
                       @RequestParam(name = "range", required = false, defaultValue = "7d") String range,
                       @RequestParam(name = "from", required = false) String from,
                       @RequestParam(name = "to", required = false) String to,
                       @RequestParam(name = "provider", required = false) Long providerId,
                       @RequestParam(name = "q", required = false) String q,
                       @RequestParam(name = "page", required = false, defaultValue = "1") Integer page,
                       @RequestParam(name = "size", required = false, defaultValue = "20") Integer size) {

        model.addAttribute("bh_cat", cat);
        model.addAttribute("bh_range", range);
        model.addAttribute("bh_from", from);
        model.addAttribute("bh_to", to);
        model.addAttribute("bh_provider", providerId);
        model.addAttribute("bh_q", q);
        model.addAttribute("bh_page", page == null ? 1 : page);
        model.addAttribute("bh_size", size == null ? 20 : size);

        return render(session, model, "bets");
    }

    @GetMapping("/me/vip")
    public String vip(HttpSession session, Model model) {
        return render(session, model, "vip");
    }

    @GetMapping("/me/transactions")
    public String transactions(HttpSession session, Model model) {
        return render(session, model, "transactions");
    }

    @GetMapping("/me/profitloss")
    public String profitloss(HttpSession session, Model model) {
        return render(session, model, "profitloss");
    }

    @GetMapping("/me/rewards")
    public String rewards(HttpSession session, Model model) {
        return render(session, model, "rewards");
    }

    @GetMapping("/me/referral")
    public String referral(HttpSession session, Model model) {
        return render(session, model, "referral");
    }

    @GetMapping("/me/mailbox")
    public String mailbox(HttpSession session, Model model) {
        return render(session, model, "mailbox");
    }

    @GetMapping("/me/cashback")
    public String cashback(HttpSession session, Model model) {
        return render(session, model, "cashback");
    }

    private String render(HttpSession session, Model model, String section) {
        Long uid = AuthSession.getUserId(session);
        if (uid == null) {
            return "redirect:/auth/login";
        }

        model.addAttribute("pageTitle", "Trung Tâm Của Tôi");
        model.addAttribute("contentTemplate", "client/pages/me-center");
        model.addAttribute("contentFragment", "content");
        model.addAttribute("mcSection", section);
        model.addAttribute("mc", myCenterService.build(uid));

        if ("bets".equals(section)) {
            betHistoryService.enrichModel(uid, model);
        }
        if ("vip".equals(section)) {
            model.addAttribute("vip", vipCenterService.build(uid));
        }
        if ("deposit".equals(section) || "rewards".equals(section) || "cashback".equals(section) || "referral".equals(section)) {
            model.addAttribute("promoCards", promotionPageService.getActivePromotionCards());
        }
        if ("deposit".equals(section)) {
            model.addAttribute("depositPackages", promotionPageService.getActiveDepositPackages());
        }
        return "client/layout";
    }
}
