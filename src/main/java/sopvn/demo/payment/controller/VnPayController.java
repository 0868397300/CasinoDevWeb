package sopvn.demo.payment.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.HtmlUtils;
import org.springframework.web.util.UriComponentsBuilder;
import sopvn.demo.auth.session.AuthSession;
import sopvn.demo.auth.service.SingleLoginSessionService;
import sopvn.demo.payment.service.ClientDepositService;
import sopvn.demo.payment.service.WithdrawClientService;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Map;

@Controller
public class VnPayController {

    private static final Logger log = LoggerFactory.getLogger(VnPayController.class);

    private static final String MOBILE_APP_SCHEME = "casinoapp";
    private static final String MOBILE_APP_HOST = "payment";
    private static final String MOBILE_APP_RETURN_PATH = "/vnpay-return";

    private final ClientDepositService clientDepositService;
    private final WithdrawClientService withdrawClientService;
    private final SingleLoginSessionService singleLoginSessionService;

    public VnPayController(ClientDepositService clientDepositService,
                           WithdrawClientService withdrawClientService,
                           SingleLoginSessionService singleLoginSessionService) {
        this.clientDepositService = clientDepositService;
        this.withdrawClientService = withdrawClientService;
        this.singleLoginSessionService = singleLoginSessionService;
    }

    private void protectExternalPaymentSession(HttpSession session, Long userId) {
        if (session == null || userId == null) return;
        long until = System.currentTimeMillis() + 20 * 60 * 1000L;
        session.setAttribute("EXTERNAL_PAYMENT_UNTIL", until);
        session.setAttribute("SINGLE_LOGIN_TOUCH_LAST", System.currentTimeMillis());
        singleLoginSessionService.extendWebForExternalPayment(userId, session.getId(), 20 * 60);
    }

    @PostMapping("/me/deposit/vnpay/create")
    public String createPayment(HttpSession session,
                                HttpServletRequest request,
                                Model model,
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
            ClientDepositService.PaymentCreationResult creation = clientDepositService.createPayment(
                    userId, packageId, amount, bankCode, promotionId, request);
            ClientDepositService.OrderChipBreakdown chips =
                    clientDepositService.calculateOrderChipBreakdown(creation.order());

            model.addAttribute("pageTitle", "Mô phỏng lệnh nạp");
            model.addAttribute("contentTemplate", "client/pages/deposit-simulation");
            model.addAttribute("contentFragment", "content");
            model.addAttribute("depositSimulationOrder", creation.order());
            model.addAttribute("depositSimulationPaymentUrl", creation.paymentUrl());
            model.addAttribute("depositSimulationReused", creation.duplicate());
            model.addAttribute("depositSimulationChips", chips);
            model.addAttribute("depositSimulationWindowMinutes", 15);
            protectExternalPaymentSession(session, userId);
            return "client/layout";
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("depositError", ex.getMessage());
            return "redirect:/me/deposit";
        }
    }


    @GetMapping("/me/deposit/orders/{orderCode}/resume")
    public String resumePayment(HttpSession session,
                                HttpServletRequest request,
                                Model model,
                                RedirectAttributes redirectAttributes,
                                @PathVariable String orderCode) {
        Long userId = AuthSession.getUserId(session);
        if (userId == null) {
            return "redirect:/auth/login";
        }
        try {
            ClientDepositService.PaymentCreationResult creation =
                    clientDepositService.resumePayment(userId, orderCode, request, false);
            ClientDepositService.OrderChipBreakdown chips =
                    clientDepositService.calculateOrderChipBreakdown(creation.order());
            model.addAttribute("pageTitle", "Mô phỏng lệnh nạp");
            model.addAttribute("contentTemplate", "client/pages/deposit-simulation");
            model.addAttribute("contentFragment", "content");
            model.addAttribute("depositSimulationOrder", creation.order());
            model.addAttribute("depositSimulationPaymentUrl", creation.paymentUrl());
            model.addAttribute("depositSimulationReused", true);
            model.addAttribute("depositSimulationChips", chips);
            model.addAttribute("depositSimulationWindowMinutes", 15);
            protectExternalPaymentSession(session, userId);
            return "client/layout";
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("depositError", ex.getMessage());
            return "redirect:/me/deposit";
        }
    }

    @PostMapping("/me/deposit/orders/{orderCode}/cancel")
    public String cancelPayment(HttpSession session,
                                RedirectAttributes redirectAttributes,
                                @PathVariable String orderCode) {
        Long userId = AuthSession.getUserId(session);
        if (userId == null) {
            return "redirect:/auth/login";
        }
        try {
            clientDepositService.cancelPendingOrder(userId, orderCode);
            redirectAttributes.addFlashAttribute("depositSuccess", "Đã hủy lệnh nạp " + orderCode + ".");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("depositError", ex.getMessage());
        }
        return "redirect:/me/deposit";
    }

    @GetMapping("/me/deposit/orders/{orderCode}/status")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> webDepositOrderStatus(
            HttpSession session,
            @PathVariable String orderCode) {
        Long userId = AuthSession.getUserId(session);
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("status", "UNAUTHORIZED", "message", "Phiên đăng nhập đã hết hạn."));
        }
        try {
            var order = clientDepositService.findUserOrder(userId, orderCode);
            var chips = clientDepositService.calculateOrderChipBreakdown(order);
            return ResponseEntity.ok(Map.of(
                    "orderCode", order.getOrderCode(),
                    "status", order.getStatus(),
                    "completedAt", order.getCompletedAt() == null ? "" : order.getCompletedAt().toString(),
                    "baseChip", chips.baseChip(),
                    "bonusChip", chips.packageBonusChip() + chips.paymentBonusChip() + chips.promotionBonusChip(),
                    "totalChip", chips.totalChip()
            ));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(Map.of(
                    "status", "ERROR",
                    "message", ex.getMessage() == null ? "Không tải được trạng thái đơn nạp." : ex.getMessage()
            ));
        }
    }

    @GetMapping("/payment/vnpay/return")
    public String paymentReturn(@RequestParam Map<String, String> params,
                                Model model,
                                HttpSession session) {
        Long userId = AuthSession.getUserId(session);
        if (userId != null) {
            protectExternalPaymentSession(session, userId);
        }
        ReturnProcessing processing = processReturn(params);
        ClientDepositService.CallbackResult result = processing.result();
        String orderStatus = normalizeOrderStatus(result);

        model.addAttribute("pageTitle", "Kết quả nạp tiền VNPAY");
        model.addAttribute("contentTemplate", "client/pages/payment-result");
        model.addAttribute("contentFragment", "content");
        model.addAttribute("paymentResult", result);
        model.addAttribute("paymentOrder", result.order());
        model.addAttribute("paymentTxnRef", params.get("vnp_TxnRef"));
        model.addAttribute("paymentAmount", params.get("vnp_Amount"));
        model.addAttribute("paymentBankCode", params.get("vnp_BankCode"));
        model.addAttribute("paymentTxnNo", params.get("vnp_TransactionNo"));
        model.addAttribute("paymentProcessingError", processing.errorMessage());
        model.addAttribute("paymentStatusText", buildStatusText(result, orderStatus, processing.errorMessage()));
        return "client/layout";
    }

    /**
     * Return URL dành riêng cho Flutter. VNPay vẫn quay về backend trước để xác thực
     * chữ ký, đối chiếu số tiền và cập nhật đơn/ví. Sau đó trang này mới mở deep link
     * để đưa người dùng trở lại ứng dụng.
     */
    @GetMapping(value = "/payment/vnpay/mobile-return", produces = MediaType.TEXT_HTML_VALUE)
    @ResponseBody
    public ResponseEntity<String> paymentMobileReturn(@RequestParam Map<String, String> params) {
        ReturnProcessing processing = processReturn(params);
        ClientDepositService.CallbackResult result = processing.result();
        String orderStatus = normalizeOrderStatus(result);
        String statusText = buildStatusText(result, orderStatus, processing.errorMessage());
        String orderCode = result.order() == null
                ? params.getOrDefault("vnp_TxnRef", "")
                : result.order().getOrderCode();

        String deepLink = UriComponentsBuilder.newInstance()
                .scheme(MOBILE_APP_SCHEME)
                .host(MOBILE_APP_HOST)
                .path(MOBILE_APP_RETURN_PATH)
                .queryParam("orderCode", orderCode == null ? "" : orderCode)
                .queryParam("status", orderStatus)
                .queryParam("responseCode", result.responseCode())
                .queryParam("signatureValid", result.signatureValid())
                .queryParam("amountMatched", result.amountMatched())
                .queryParam("message", statusText)
                .build()
                .encode(StandardCharsets.UTF_8)
                .toUriString();

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/html;charset=UTF-8"))
                .body(buildMobileReturnHtml(deepLink, orderCode, orderStatus, statusText));
    }

    @GetMapping("/payment/vnpay/ipn")
    @ResponseBody
    public Map<String, String> paymentIpn(@RequestParam Map<String, String> params) {
        try {
            return clientDepositService.handleIpn(params);
        } catch (Exception ex) {
            log.error("VNPAY IPN processing failed for order {}", params.get("vnp_TxnRef"), ex);
            return Map.of(
                    "RspCode", "99",
                    "Message", "Internal processing error"
            );
        }
    }

    private ReturnProcessing processReturn(Map<String, String> params) {
        try {
            return new ReturnProcessing(clientDepositService.handleReturn(params), null);
        } catch (Exception ex) {
            String orderCode = params == null ? null : params.get("vnp_TxnRef");
            log.error("VNPAY return processing failed for order {}", orderCode, ex);

            ClientDepositService.CallbackResult inspected;
            try {
                inspected = clientDepositService.inspectCallback(params);
            } catch (Exception inspectEx) {
                log.error("Cannot inspect VNPAY callback after processing failure for order {}",
                        orderCode, inspectEx);
                inspected = new ClientDepositService.CallbackResult(
                        null, false, false, false,
                        params == null ? "99" : params.getOrDefault("vnp_ResponseCode", "99")
                );
            }
            return new ReturnProcessing(inspected, safeErrorMessage(ex));
        }
    }

    private String safeErrorMessage(Exception ex) {
        String message = ex == null || ex.getMessage() == null
                ? "Lỗi xử lý giao dịch không xác định."
                : ex.getMessage().replace('\r', ' ').replace('\n', ' ').trim();
        if (message.isBlank()) {
            message = "Lỗi xử lý giao dịch không xác định.";
        }
        return message.length() > 240 ? message.substring(0, 240) : message;
    }

    private String normalizeOrderStatus(ClientDepositService.CallbackResult result) {
        return result.order() == null || result.order().getStatus() == null
                ? "UNKNOWN"
                : result.order().getStatus().trim().toUpperCase();
    }

    private String buildStatusText(ClientDepositService.CallbackResult result,
                                   String orderStatus,
                                   String processingError) {
        if (processingError != null && !processingError.isBlank()) {
            return "VNPAY đã trả kết quả nhưng hệ thống chưa xử lý hoàn tất. "
                    + "Bạn có thể tải lại trang hoặc dùng chức năng đối soát. Chi tiết: "
                    + processingError;
        }
        if (!result.signatureValid()) {
            return "Chữ ký phản hồi không hợp lệ. Hệ thống không thay đổi trạng thái đơn và không cộng CHIP.";
        }
        if (!result.amountMatched()) {
            return "Số tiền VNPAY trả về không khớp với đơn nạp. Hệ thống chưa cộng CHIP và cần đối soát.";
        }
        return switch (orderStatus) {
            case "SUCCESS" -> "VNPAY đã xác nhận thành công và hệ thống đã cộng CHIP vào ví.";
            case "FAILED" -> "Giao dịch không thành công hoặc đã bị hủy. Hệ thống không cộng CHIP.";
            case "EXPIRED" -> "Đơn nạp đã hết thời gian thanh toán 15 phút.";
            case "PENDING" -> "Đơn đang chờ VNPAY xác nhận. Ứng dụng sẽ tiếp tục cập nhật trạng thái.";
            default -> "Chưa xác định được trạng thái đơn nạp.";
        };
    }

    private String buildMobileReturnHtml(String deepLink,
                                         String orderCode,
                                         String orderStatus,
                                         String statusText) {
        String safeDeepLink = HtmlUtils.htmlEscape(deepLink);
        String androidIntent = deepLink.replaceFirst(
                "^casinoapp://", "intent://")
                + "#Intent;scheme=casinoapp;package=com.example.semester4;end";
        String safeAndroidIntent = HtmlUtils.htmlEscape(androidIntent);
        String safeOrderCode = HtmlUtils.htmlEscape(orderCode == null ? "" : orderCode);
        String safeStatus = HtmlUtils.htmlEscape(orderStatus);
        String safeStatusText = HtmlUtils.htmlEscape(statusText);
        boolean success = "SUCCESS".equalsIgnoreCase(orderStatus);
        String accent = success ? "#2ecc71" : "#f0b90b";

        return """
                <!doctype html>
                <html lang="vi">
                <head>
                  <meta charset="utf-8">
                  <meta name="viewport" content="width=device-width,initial-scale=1">
                  <title>Quay lại ứng dụng</title>
                  <style>
                    body{margin:0;background:#0f1014;color:#fff;font-family:Arial,sans-serif;display:grid;place-items:center;min-height:100vh;padding:20px;box-sizing:border-box}
                    .card{width:min(460px,100%%);background:#191b22;border:1px solid #343743;border-radius:20px;padding:26px;text-align:center;box-shadow:0 20px 60px rgba(0,0,0,.35)}
                    .badge{display:inline-block;padding:7px 12px;border-radius:999px;background:%s22;color:%s;font-weight:700}
                    h1{font-size:22px;margin:18px 0 8px}.muted{color:#b7bbc8;line-height:1.5}.code{font-family:monospace;color:#f4d06f;margin-top:12px}
                    a{display:block;margin-top:22px;padding:14px 18px;border-radius:12px;background:%s;color:#111;text-decoration:none;font-weight:800}
                  </style>
                </head>
                <body>
                  <main class="card">
                    <div class="badge">%s</div>
                    <h1>Đang quay lại ứng dụng</h1>
                    <p class="muted">%s</p>
                    <div class="code">%s</div>
                    <a id="return-app" href="%s" data-android-intent="%s">Mở lại Casino App</a>
                    <p class="muted" style="font-size:12px;margin-top:12px">Nếu trình duyệt chặn tự động mở ứng dụng, hãy bấm nút phía trên.</p>
                  </main>
                  <script>
                    window.addEventListener('load', function () {
                      var link = document.getElementById('return-app');
                      var isAndroid = /Android/i.test(navigator.userAgent);
                      var opened = false;

                      function openDirectScheme() {
                        if (opened) return;
                        opened = true;
                        window.location.href = link.href;

                        // Một số bản Chrome chặn custom scheme khi redirect tự động.
                        // Nếu trang vẫn còn hiển thị, thử Android intent như lớp fallback.
                        if (isAndroid) {
                          window.setTimeout(function () {
                            if (document.visibilityState === 'visible') {
                              window.location.href = link.getAttribute('data-android-intent');
                            }
                          }, 700);
                        }
                      }

                      link.addEventListener('click', function (event) {
                        if (!isAndroid) return;
                        event.preventDefault();
                        window.location.href = link.getAttribute('data-android-intent');
                      });

                      window.setTimeout(openDirectScheme, 80);
                    });
                  </script>
                </body>
                </html>
                """.formatted(
                accent, accent, accent, safeStatus, safeStatusText,
                safeOrderCode, safeDeepLink, safeAndroidIntent);
    }

    private record ReturnProcessing(ClientDepositService.CallbackResult result,
                                    String errorMessage) {
    }

}
