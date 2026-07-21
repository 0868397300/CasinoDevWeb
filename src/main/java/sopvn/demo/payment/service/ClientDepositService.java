package sopvn.demo.payment.service;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sopvn.demo.core.entity.UserEntity;
import sopvn.demo.core.repository.UserRepository;
import sopvn.demo.payment.entity.DepositEventEntity;
import sopvn.demo.payment.entity.DepositOrderEntity;
import sopvn.demo.payment.entity.DepositPackageEntity;
import sopvn.demo.payment.entity.PaymentGatewayConfigEntity;
import sopvn.demo.payment.repository.DepositEventRepository;
import sopvn.demo.payment.repository.DepositOrderRepository;
import sopvn.demo.payment.repository.DepositPackageRepository;
import sopvn.demo.payment.repository.PaymentGatewayConfigRepository;
import sopvn.demo.promo.entity.PromotionEntity;
import sopvn.demo.promo.repository.PromotionRepository;
import sopvn.demo.promo.service.PromotionRewardService;
import sopvn.demo.wallet.entity.WalletEntity;
import sopvn.demo.wallet.entity.WalletLedgerEntryEntity;
import sopvn.demo.wallet.repository.WalletLedgerEntryRepository;
import sopvn.demo.wallet.repository.WalletRepository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class ClientDepositService {

    private static final String VNPAY_PAY_URL = "https://sandbox.vnpayment.vn/paymentv2/vpcpay.html";
    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter VNPAY_DATE = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final DepositOrderRepository depositOrderRepository;
    private final DepositPackageRepository depositPackageRepository;
    private final DepositEventRepository depositEventRepository;
    private final PaymentGatewayConfigRepository paymentGatewayConfigRepository;
    private final WalletRepository walletRepository;
    private final WalletLedgerEntryRepository walletLedgerEntryRepository;
    private final UserRepository userRepository;
    private final PromotionRepository promotionRepository;
    private final PromotionRewardService promotionRewardService;
    private final WithdrawClientService withdrawClientService;
    private final DepositOrderLifecycleService depositOrderLifecycleService;

    public ClientDepositService(DepositOrderRepository depositOrderRepository,
                                DepositPackageRepository depositPackageRepository,
                                DepositEventRepository depositEventRepository,
                                PaymentGatewayConfigRepository paymentGatewayConfigRepository,
                                WalletRepository walletRepository,
                                WalletLedgerEntryRepository walletLedgerEntryRepository,
                                UserRepository userRepository,
                                PromotionRepository promotionRepository,
                                PromotionRewardService promotionRewardService,
                                WithdrawClientService withdrawClientService,
                                DepositOrderLifecycleService depositOrderLifecycleService) {
        this.depositOrderRepository = depositOrderRepository;
        this.depositPackageRepository = depositPackageRepository;
        this.depositEventRepository = depositEventRepository;
        this.paymentGatewayConfigRepository = paymentGatewayConfigRepository;
        this.walletRepository = walletRepository;
        this.walletLedgerEntryRepository = walletLedgerEntryRepository;
        this.userRepository = userRepository;
        this.promotionRepository = promotionRepository;
        this.promotionRewardService = promotionRewardService;
        this.withdrawClientService = withdrawClientService;
        this.depositOrderLifecycleService = depositOrderLifecycleService;
    }

    @Transactional
    public String createPaymentUrl(Long userId,
                                   Long packageId,
                                   BigDecimal customAmount,
                                   String bankCode,
                                   Long promotionId,
                                   HttpServletRequest request) {
        PaymentGatewayConfigEntity config = getSandboxConfig();
        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản người dùng."));
        withdrawClientService.ensureBankLinkedForDeposit(userId);

        DepositPackageEntity depositPackage = null;
        BigDecimal amount;
        if (packageId != null) {
            depositPackage = depositPackageRepository.findById(packageId)
                    .filter(pkg -> Boolean.TRUE.equals(pkg.getIsActive()))
                    .orElseThrow(() -> new IllegalArgumentException("Gói nạp không hợp lệ hoặc đã tắt."));
            amount = depositPackage.getPriceAmount();
        } else {
            amount = customAmount;
        }

        validateAmount(amount);
        PromotionEntity selectedPromotion = resolvePromotion(userId, promotionId, amount);

        DepositOrderEntity order = new DepositOrderEntity();
        order.setUser(user);
        order.setDepositPackage(depositPackage);
        order.setSelectedPromotion(selectedPromotion);
        order.setOrderCode(generateOrderCode());
        order.setAmount(amount);
        order.setStatus("PENDING");
        order.setGateway("VNPAY_SANDBOX");
        order.setCreatedAt(LocalDateTime.now(ZoneOffset.UTC));
        depositOrderRepository.save(order);

        Map<String, String> createdPayload = new LinkedHashMap<>();
        createdPayload.put("orderCode", order.getOrderCode());
        createdPayload.put("amount", amount.toPlainString());
        createdPayload.put("bankCode", normalizeBankCode(bankCode) == null ? "AUTO" : normalizeBankCode(bankCode));
        createdPayload.put("packageId", depositPackage == null ? "" : String.valueOf(depositPackage.getId()));
        createdPayload.put("promotionId", selectedPromotion == null ? "" : String.valueOf(selectedPromotion.getId()));
        logEvent(order, "ORDER_CREATED", createdPayload, true);

        LocalDateTime now = LocalDateTime.now(VN_ZONE);
        String createDate = now.format(VNPAY_DATE);
        String expireDate = now.plusMinutes(15).format(VNPAY_DATE);

        String returnUrl = resolveAbsoluteUrl(config.getReturnUrl(), request, "/payment/vnpay/return");
        String ipAddr = resolveClientIp(request);
        String cleanBankCode = normalizeBankCode(bankCode);

        Map<String, String> params = new LinkedHashMap<>();
        params.put("vnp_Version", "2.1.0");
        params.put("vnp_Command", "pay");
        params.put("vnp_TmnCode", config.getMerchantCode());
        params.put("vnp_Amount", amount.multiply(BigDecimal.valueOf(100)).toBigInteger().toString());
        params.put("vnp_CreateDate", createDate);
        params.put("vnp_CurrCode", "VND");
        params.put("vnp_IpAddr", ipAddr);
        params.put("vnp_Locale", "vn");
        params.put("vnp_OrderInfo", VnPaySupport.sanitizeOrderInfo("Nap tien cho don " + order.getOrderCode()));
        params.put("vnp_OrderType", "other");
        params.put("vnp_ReturnUrl", returnUrl);
        params.put("vnp_TxnRef", order.getOrderCode());
        params.put("vnp_ExpireDate", expireDate);
        if (cleanBankCode != null && !cleanBankCode.isBlank()) {
            params.put("vnp_BankCode", cleanBankCode);
        }

        String query = VnPaySupport.buildQueryString(params);
        String secureHash = VnPaySupport.hmacSha512(config.getSecret(), VnPaySupport.buildHashData(params));
        return VNPAY_PAY_URL + "?" + query + "&vnp_SecureHash=" + secureHash;
    }

    @Transactional
    public CallbackResult handleReturn(Map<String, String> params) {
        PaymentGatewayConfigEntity config = getSandboxConfig();
        CallbackResult result = analyzeCallback(params, config.getSecret());
        logEvent(result.order(), "USER_RETURN", params, result.signatureValid());

        if (result.signatureValid() && result.amountMatched() && result.order() != null) {
            if (result.success() && depositOrderLifecycleService.mayStillBeConfirmed(result.order().getStatus())) {
                // Fallback cho môi trường local khi IPN chưa public ra Internet.
                finalizeSuccessfulOrder(result.order(), params);
            } else if (!result.success()) {
                // Local sandbox thường không gọi được IPN, vì vậy phải chốt FAILED ngay ở return URL.
                markFailedIfPending(result.order(), params);
            }
        }
        return analyzeCallback(params, config.getSecret());
    }

    @Transactional
    public Map<String, String> handleIpn(Map<String, String> params) {
        PaymentGatewayConfigEntity config = getSandboxConfig();
        CallbackResult result = analyzeCallback(params, config.getSecret());
        logEvent(result.order(), "IPN_RECEIVED", params, result.signatureValid());

        Map<String, String> response = new LinkedHashMap<>();
        if (!result.signatureValid()) {
            response.put("RspCode", "97");
            response.put("Message", "Invalid signature");
            return response;
        }
        if (result.order() == null) {
            response.put("RspCode", "01");
            response.put("Message", "Order not found");
            return response;
        }
        if (!result.amountMatched()) {
            response.put("RspCode", "04");
            response.put("Message", "Invalid amount");
            return response;
        }
        if (!result.success()) {
            markFailedIfPending(result.order(), params);
            response.put("RspCode", "00");
            response.put("Message", "Confirm failure");
            return response;
        }
        if (!depositOrderLifecycleService.mayStillBeConfirmed(result.order().getStatus())) {
            response.put("RspCode", "02");
            response.put("Message", "Order already confirmed");
            return response;
        }

        finalizeSuccessfulOrder(result.order(), params);
        response.put("RspCode", "00");
        response.put("Message", "Confirm success");
        return response;
    }

    private CallbackResult analyzeCallback(Map<String, String> params, String secretKey) {
        String txnRef = trim(params.get("vnp_TxnRef"));
        DepositOrderEntity order = txnRef == null ? null : depositOrderRepository.findDetailedByOrderCode(txnRef).orElse(null);
        boolean signatureValid = VnPaySupport.validateSignature(params, secretKey);
        boolean success = "00".equals(params.get("vnp_ResponseCode")) && "00".equals(params.get("vnp_TransactionStatus"));
        boolean amountMatched = false;
        if (order != null) {
            try {
                long callbackAmount = Long.parseLong(params.getOrDefault("vnp_Amount", "0"));
                long expected = order.getAmount().multiply(BigDecimal.valueOf(100)).longValue();
                amountMatched = callbackAmount == expected;
            } catch (Exception ignored) {
                amountMatched = false;
            }
        }
        String responseCode = params.getOrDefault("vnp_ResponseCode", "99");
        return new CallbackResult(order, signatureValid, success, amountMatched, responseCode);
    }

    private void finalizeSuccessfulOrder(DepositOrderEntity order, Map<String, String> params) {
        // Cho phép callback hợp lệ đến trễ khôi phục một đơn vừa bị đánh dấu EXPIRED.
        if (!depositOrderLifecycleService.mayStillBeConfirmed(order.getStatus())) {
            return;
        }

        long chipToAdd = calculateDepositChip(order);
        WalletEntity wallet = walletRepository.findByUserId(order.getUser().getId())
                .orElseThrow(() -> new IllegalStateException("Không tìm thấy ví của người dùng."));

        String depositIdem = "DEP_VNPAY_" + order.getOrderCode();
        boolean depositAlreadyCredited = walletLedgerEntryRepository.existsByIdempotencyKey(depositIdem)
                || walletLedgerEntryRepository.existsByTypeAndDirectionAndRefTypeAndRefId(
                        "DEPOSIT", "CREDIT", "DEPOSIT_ORDER", order.getId());
        if (!depositAlreadyCredited) {
            wallet.setAvailableBalance(nvl(wallet.getAvailableBalance()) + chipToAdd);
            wallet.setLifetimeEarned(nvl(wallet.getLifetimeEarned()) + chipToAdd);

            WalletLedgerEntryEntity ledger = new WalletLedgerEntryEntity();
            ledger.setWallet(wallet);
            ledger.setType("DEPOSIT");
            ledger.setDirection("CREDIT");
            ledger.setAmount(chipToAdd);
            ledger.setRefType("DEPOSIT_ORDER");
            ledger.setRefId(order.getId());
            ledger.setIdempotencyKey(depositIdem);
            ledger.setCreatedAt(LocalDateTime.now());
            walletLedgerEntryRepository.save(ledger);
        }

        order.setStatus("SUCCESS");
        order.setCompletedAt(LocalDateTime.now(ZoneOffset.UTC));
        order.setBankCode(trim(params.get("vnp_BankCode")));
        order.setVnpTransactionNo(trim(params.get("vnp_TransactionNo")));
        order.setPayDate(parseVnPayDate(params.get("vnp_PayDate")));
        depositOrderRepository.save(order);

        long promoChip = 0L;
        if (order.getSelectedPromotion() != null && order.getSelectedPromotion().getId() != null) {
            promoChip = promotionRewardService.applySelectedDepositPromotion(
                    order, wallet, order.getSelectedPromotion().getId());
        }
        if (promoChip > 0L || chipToAdd > 0L) {
            walletRepository.save(wallet);
        }
        logEvent(order, "STATUS_SUCCESS", params, true);
    }


    private LocalDateTime parseVnPayDate(String raw) {
        String value = trim(raw);
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDateTime.parse(value, VNPAY_DATE);
        } catch (Exception ex) {
            throw new IllegalArgumentException("vnp_PayDate không đúng định dạng: " + value, ex);
        }
    }

    private void markFailedIfPending(DepositOrderEntity order, Map<String, String> params) {
        if (order == null || !"PENDING".equalsIgnoreCase(order.getStatus())) {
            return;
        }
        order.setStatus("FAILED");
        order.setCompletedAt(LocalDateTime.now(ZoneOffset.UTC));
        order.setBankCode(trim(params.get("vnp_BankCode")));
        order.setVnpTransactionNo(trim(params.get("vnp_TransactionNo")));
        order.setPayDate(parseVnPayDate(params.get("vnp_PayDate")));
        depositOrderRepository.save(order);
        logEvent(order, "STATUS_FAILED", params, true);
    }

    private void logEvent(DepositOrderEntity order, String eventType, Map<String, String> params, boolean signatureOk) {
        if (order == null) {
            return;
        }
        DepositEventEntity event = new DepositEventEntity();
        event.setDepositOrder(order);
        event.setEventType(eventType);
        event.setRawPayload(VnPaySupport.buildQueryString(params));
        event.setSignatureOk(signatureOk);
        event.setCreatedAt(LocalDateTime.now(ZoneOffset.UTC));
        depositEventRepository.save(event);
    }

    private PromotionEntity resolvePromotion(Long userId, Long promotionId, BigDecimal amount) {
        if (promotionId == null) {
            return null;
        }

        PromotionEntity promotion = promotionRepository.findActiveById(promotionId)
                .orElseThrow(() -> new IllegalArgumentException("Khuyến mãi đã hết hạn hoặc không tồn tại."));

        promotionRewardService.validateSelectedDepositPromotion(
                userId, promotionId, amount == null ? 0L : amount.longValue());
        return promotion;
    }

    private PaymentGatewayConfigEntity getSandboxConfig() {
        return paymentGatewayConfigRepository.findFirstByGatewayAndModeOrderByIdDesc("VNPAY", "SANDBOX")
                .orElseThrow(() -> new IllegalStateException("Chưa cấu hình payment.payment_gateway_configs cho VNPAY SANDBOX."));
    }

    private String resolveAbsoluteUrl(String configuredUrl, HttpServletRequest request, String fallbackPath) {
        String scheme = request.getHeader("X-Forwarded-Proto");
        if (scheme == null || scheme.isBlank()) {
            scheme = request.getScheme();
        }
        String requestHost = request.getHeader("X-Forwarded-Host");
        if (requestHost == null || requestHost.isBlank()) {
            requestHost = request.getServerName()
                    + ((request.getServerPort() == 80 || request.getServerPort() == 443)
                    ? ""
                    : ":" + request.getServerPort());
        }

        if (configuredUrl != null && !configuredUrl.isBlank()) {
            String value = configuredUrl.trim();
            try {
                java.net.URI configured = java.net.URI.create(value);
                String configuredHost = configured.getHost();
                String incomingHostOnly = requestHost;
                int colon = incomingHostOnly.indexOf(':');
                if (colon >= 0) {
                    incomingHostOnly = incomingHostOnly.substring(0, colon);
                }

                boolean configuredLoopback = configuredHost != null
                        && ("localhost".equalsIgnoreCase(configuredHost)
                        || "127.0.0.1".equals(configuredHost)
                        || "::1".equals(configuredHost));
                boolean incomingLoopback = "localhost".equalsIgnoreCase(incomingHostOnly)
                        || "127.0.0.1".equals(incomingHostOnly)
                        || "::1".equals(incomingHostOnly);

                // Khi mobile gọi backend qua IP Wi-Fi, không được trả return_url localhost
                // vì localhost trong trình duyệt điện thoại là chính điện thoại.
                if (configuredLoopback && !incomingLoopback) {
                    String path = configured.getRawPath();
                    if (path == null || path.isBlank()) {
                        path = request.getContextPath() + fallbackPath;
                    }
                    String query = configured.getRawQuery() == null ? "" : "?" + configured.getRawQuery();
                    return scheme + "://" + requestHost + path + query;
                }
            } catch (IllegalArgumentException ignored) {
                // URL cấu hình không hợp lệ sẽ rơi xuống URL được dựng từ request.
            }
            return value;
        }
        return scheme + "://" + requestHost + request.getContextPath() + fallbackPath;
    }

    private String resolveClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    private String normalizeBankCode(String bankCode) {
        String value = trim(bankCode);
        if (value == null || value.isBlank()) {
            return null;
        }

        String upper = value.toUpperCase(Locale.ROOT);
        return switch (upper) {
            // Tài khoản Sandbox hiện tại không được bật kênh VNPAYQR trực tiếp.
            // Không gửi vnp_BankCode để VNPAY mở màn hình chọn phương thức/ngân hàng,
            // vẫn giữ nguyên số tiền của đơn và tránh lỗi "Ngân hàng thanh toán không được hỗ trợ".
            case "QR", "VNPAYQR" -> null;
            case "BANKING", "VNBANK" -> "VNBANK";
            case "THẺ QT", "THE QT", "INTCARD", "INTERNATIONAL" -> "INTCARD";
            case "AUTO", "TU_CHON", "TUCHON", "MAC_DINH", "DEFAULT" -> null;
            default -> {
                if ("VNPAYQR".equals(upper) || "VNBANK".equals(upper) || "INTCARD".equals(upper)) {
                    yield upper;
                }
                yield null;
            }
        };
    }

    private void validateAmount(BigDecimal amount) {
        if (amount == null) {
            throw new IllegalArgumentException("Bạn chưa nhập số tiền nạp.");
        }
        if (amount.compareTo(BigDecimal.valueOf(50_000L)) < 0) {
            throw new IllegalArgumentException("Số tiền nạp tối thiểu là 50.000đ.");
        }
        if (amount.compareTo(BigDecimal.valueOf(300_000_000L)) > 0) {
            throw new IllegalArgumentException("Số tiền nạp tối đa là 300.000.000đ.");
        }
    }

    private long calculateDepositChip(DepositOrderEntity order) {
        if (order.getDepositPackage() != null) {
            long bonus = order.getDepositPackage().getBonusChip() == null ? 0L : order.getDepositPackage().getBonusChip();
            return nvl(order.getDepositPackage().getChipAmount()) + bonus;
        }
        return order.getAmount().longValue() / 1000L;
    }

    private String generateOrderCode() {
        return "DEP" + System.currentTimeMillis() + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase(Locale.ROOT);
    }

    private String trim(String value) {
        return value == null ? null : value.trim();
    }

    private long nvl(Long value) {
        return value == null ? 0L : value;
    }

    public record CallbackResult(DepositOrderEntity order,
                                 boolean signatureValid,
                                 boolean success,
                                 boolean amountMatched,
                                 String responseCode) {
    }
}
