package sopvn.demo.client.controller;

import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import sopvn.demo.auth.session.AuthSession;
import sopvn.demo.client.service.MyCenterService;

@Controller
public class MyCenterController {

    private final MyCenterService myCenterService;

    public MyCenterController(MyCenterService myCenterService) {
        this.myCenterService = myCenterService;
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
    public String bets(HttpSession session, Model model) {
        return render(session, model, "bets");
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
        if (uid == null) return "redirect:/auth/login";

        model.addAttribute("pageTitle", "Trung Tâm Của Tôi");
        model.addAttribute("contentTemplate", "client/pages/me-center");
        model.addAttribute("contentFragment", "content");
        model.addAttribute("mcSection", section);
        model.addAttribute("mc", myCenterService.build(uid));
        return "client/layout";
    }
}