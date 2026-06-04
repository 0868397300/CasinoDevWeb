package sopvn.demo.payment.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import sopvn.demo.payment.entity.DepositEventEntity;
import sopvn.demo.payment.repository.DepositEventRepository;

@Controller
@RequestMapping("/admin/payments")
public class AdminDepositEventController {

    @Autowired
    private DepositEventRepository depositEventRepository;

    @GetMapping("/events")
    public String viewDepositEvents(Model model,
                                    @RequestParam(required = false) String keyword,
                                    @RequestParam(required = false) Boolean signatureOk,
                                    @RequestParam(defaultValue = "0") int page,
                                    @RequestParam(defaultValue = "20") int size) {

        Page<DepositEventEntity> eventPage = depositEventRepository.searchEvents(
                keyword != null ? keyword.trim() : null,
                signatureOk,
                PageRequest.of(page, size, Sort.by("createdAt").descending())
        );

        model.addAttribute("eventPage", eventPage);
        model.addAttribute("keyword", keyword);
        model.addAttribute("signatureOk", signatureOk);
        model.addAttribute("activeModule", "PAYMENT");
        model.addAttribute("activeTab", "PAYMENT_EVENTS");

        return "admin/payment/admin-deposit-events";
    }
}
