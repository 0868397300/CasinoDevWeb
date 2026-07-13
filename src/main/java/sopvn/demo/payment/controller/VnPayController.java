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
import sopvn.demo.payment.service.WithdrawClientService;

import java.math.BigDecimal;
import java.util.Map;

@Controller
public class VnPayController {

    private final ClientDepositService clientDepositService;
    private final WithdrawClientService withdrawClientService;

    public VnPayController(ClientDepositService clientDepositService,
                           WithdrawClientService withdrawClientService) {
        this.clientDepositService = clientDepositService;
        this.withdrawClientService = withdrawClientService;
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
        if (!withdrawClientService.isBankLinked(userId)) {
            redirectAttributes.addFlashAttribute("bankNotice", "Bạn cần liên kết tài khoản ngân hàng trước khi nạp tiền.");
            return "redirect:/me/bank";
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
        model.addAttribute("paymentOrder", result.order());
        model.addAttribute("paymentTxnRef", params.get("vnp_TxnRef"));
        model.addAttribute("paymentAmount", params.get("vnp_Amount"));
        model.addAttribute("paymentBankCode", params.get("vnp_BankCode"));
        model.addAttribute("paymentTxnNo", params.get("vnp_TransactionNo"));
        String orderStatus = result.order() == null || result.order().getStatus() == null
                ? "UNKNOWN"
                : result.order().getStatus().toUpperCase();
        String statusText;
        if (!result.signatureValid()) {
            statusText = "Chữ ký phản hồi không hợp lệ. Hệ thống không thay đổi trạng thái đơn và không cộng CHIP.";
        } else if (!result.amountMatched()) {
            statusText = "Số tiền VNPAY trả về không khớp với đơn nạp. Hệ thống chưa cộng CHIP và cần đối soát.";
        } else {
            statusText = switch (orderStatus) {
                case "SUCCESS" -> "VNPAY đã xác nhận thành công và hệ thống đã cộng CHIP vào ví.";
                case "FAILED" -> "Giao dịch không thành công hoặc đã bị hủy. Hệ thống không cộng CHIP.";
                case "EXPIRED" -> "Đơn nạp đã hết thời gian thanh toán 15 phút.";
                case "PENDING" -> "Đơn đang chờ VNPAY xác nhận. Vui lòng kiểm tra lại lịch sử giao dịch sau ít phút.";
                default -> "Chưa xác định được trạng thái đơn nạp.";
            };
        }
        model.addAttribute("paymentStatusText", statusText);
        return "client/layout";
    }

    @GetMapping("/payment/vnpay/ipn")
    @ResponseBody
    public Map<String, String> paymentIpn(@RequestParam Map<String, String> params) {
        return clientDepositService.handleIpn(params);
    }
}
