package sopvn.demo.payment.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import sopvn.demo.auth.session.AuthSession;
import sopvn.demo.payment.service.ClientDepositService;

import java.math.BigDecimal;
import java.util.Map;

@Controller
public class VnPayController {

    private final ClientDepositService clientDepositService;

    public VnPayController(ClientDepositService clientDepositService) {
        this.clientDepositService = clientDepositService;
    }

    @PostMapping("/me/deposit/vnpay/create")
    public String createPayment(HttpSession session,
                                HttpServletRequest request,
                                RedirectAttributes redirectAttributes,
                                @RequestParam(name = "packageId", required = false) Long packageId,
                                @RequestParam(name = "amount", required = false) BigDecimal amount,
                                @RequestParam(name = "bankCode", required = false) String bankCode,
                                @RequestParam(name = "promotionId", required = false) Long promotionId) {
        Long userId = AuthSession.getUserId(session);
        if (userId == null) {
            return "redirect:/auth/login";
        }

        try {
            String paymentUrl = clientDepositService.createPaymentUrl(userId, packageId, amount, bankCode, promotionId, request);
            return "redirect:" + paymentUrl;
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("depositError", ex.getMessage());
            return "redirect:/me/deposit";
        }
    }

    @GetMapping("/payment/vnpay/return")
    public String paymentReturn(@RequestParam Map<String, String> params, Model model) {
        var result = clientDepositService.handleReturn(params);
        model.addAttribute("pageTitle", "Kết quả nạp tiền VNPAY");
        model.addAttribute("contentTemplate", "client/pages/payment-result");
        model.addAttribute("contentFragment", "content");
        model.addAttribute("paymentResult", result);
        model.addAttribute("paymentTxnRef", params.get("vnp_TxnRef"));
        model.addAttribute("paymentAmount", params.get("vnp_Amount"));
        model.addAttribute("paymentBankCode", params.get("vnp_BankCode"));
        model.addAttribute("paymentTxnNo", params.get("vnp_TransactionNo"));
        model.addAttribute("paymentStatusText", result.success() && result.signatureValid()
                ? "Giao dịch đã được xác thực thành công."
                : (result.signatureValid() ? "Giao dịch chưa thành công." : "Chữ ký không hợp lệ."));
        return "client/layout";
    }

    @GetMapping("/payment/vnpay/ipn")
    @ResponseBody
    public Map<String, String> paymentIpn(@RequestParam Map<String, String> params) {
        return clientDepositService.handleIpn(params);
    }
}
