package sopvn.demo.payment.service;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sopvn.demo.core.entity.UserEntity;
import sopvn.demo.core.repository.UserRepository;
import sopvn.demo.payment.entity.DepositEventEntity;
import sopvn.demo.payment.event.DepositSucceededEvent;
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
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class ClientDepositService {

    private static final String VNPAY_PAY_URL = "https://sandbox.vnpayment.vn/paymentv2/vpcpay.html";
    private static final DateTimeFormatter VNPAY_DATE = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    public static final int MAX_ACTIVE_PENDING_ORDERS = 2;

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
    private final ApplicationEventPublisher eventPublisher;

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
                                DepositOrderLifecycleService depositOrderLifecycleService,
                                ApplicationEventPublisher eventPublisher) {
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
        this.eventPublisher = eventPublisher;
    }

    /**
     * Tạo hoặc tái sử dụng một đơn nạp PENDING còn hiệu lực.
     *
     * Khóa bản ghi user bảo đảm hai request double-click của cùng tài khoản không thể
     * đồng thời vượt qua bước kiểm tra trùng rồi cùng INSERT. Không cần thêm cột mới
     * vào payment.deposit_orders.
     */
    @Transactional
    public PaymentCreationResult createPayment(Long userId,
                                                Long packageId,
                                                BigDecimal customAmount,
                                                String bankCode,
                                                Long promotionId,
                                                HttpServletRequest request) {
        return createPaymentInternal(
                userId, packageId, customAmount, bankCode, promotionId, request, false);
    }

    /**
     * Luồng dành riêng cho Flutter/mobile. Đơn và cách xác nhận vẫn giống web,
     * chỉ khác vnp_ReturnUrl quay về endpoint tạo deep link mở lại ứng dụng.
     */
    @Transactional
    public PaymentCreationResult createMobilePayment(Long userId,
                                                      Long packageId,
                                                      BigDecimal customAmount,
                                                      String bankCode,
                                                      Long promotionId,
                                                      HttpServletRequest request) {
        return createPaymentInternal(
                userId, packageId, customAmount, bankCode, promotionId, request, true);
    }

    private PaymentCreationResult createPaymentInternal(Long userId,
                                                         Long packageId,
                                                         BigDecimal customAmount,
                                                         String bankCode,
                                                         Long promotionId,
                                                         HttpServletRequest request,
                                                         boolean mobileReturn) {

        PaymentGatewayConfigEntity config = getSandboxConfig();
        UserEntity user = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản người dùng."));
        withdrawClientService.ensureBankLinkedForDeposit(userId);

        // Dọn đơn cũ trước khi kiểm tra trùng để một đơn hết 15 phút không bị tái sử dụng.
        depositOrderLifecycleService.expireStalePendingOrdersForUser(userId);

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
        String cleanBankCode = normalizeBankCode(bankCode);
        LocalDateTime cutoff = LocalDateTime.now().minusMinutes(DepositOrderLifecycleService.PAYMENT_WINDOW_MINUTES);

        Long resolvedPackageId = depositPackage == null ? null : depositPackage.getId();
        Long resolvedPromotionId = selectedPromotion == null ? null : selectedPromotion.getId();
        Optional<DepositOrderEntity> reusable = depositOrderRepository.findReusablePendingOrder(
                        userId,
                        resolvedPackageId,
                        resolvedPromotionId,
                        amount,
                        cutoff,
                        PageRequest.of(0, 1))
                .stream()
                .findFirst();

        if (reusable.isPresent()) {
            DepositOrderEntity existing = reusable.get();
            Map<String, String> reusedPayload = new LinkedHashMap<>();
            reusedPayload.put("orderCode", existing.getOrderCode());
            reusedPayload.put("reason", "DUPLICATE_PENDING_REUSED");
            reusedPayload.put("bankCode", cleanBankCode == null ? "AUTO" : cleanBankCode);
            logEvent(existing, "ORDER_REUSED", reusedPayload, true);
            return new PaymentCreationResult(
                    buildPaymentUrl(existing, cleanBankCode, config, request, mobileReturn),
                    existing,
                    true
            );
        }

        int activePendingCount = depositOrderRepository.findActivePendingOrders(userId, cutoff).size();
        if (activePendingCount >= MAX_ACTIVE_PENDING_ORDERS) {
            throw new IllegalStateException(
                    "Bạn đang có 2 lệnh nạp chờ thanh toán. Hãy tiếp tục hoặc hủy một lệnh trước khi tạo lệnh mới.");
        }

        DepositOrderEntity order = new DepositOrderEntity();
        order.setUser(user);
        order.setDepositPackage(depositPackage);
        order.setSelectedPromotion(selectedPromotion);
        order.setOrderCode(generateOrderCode());
        order.setAmount(amount);
        order.setStatus("PENDING");
        order.setGateway("VNPAY_SANDBOX");
        order.setCreatedAt(LocalDateTime.now());
        order.setBankCode(cleanBankCode);
        depositOrderRepository.saveAndFlush(order);

        Map<String, String> createdPayload = new LinkedHashMap<>();
        createdPayload.put("orderCode", order.getOrderCode());
        createdPayload.put("amount", amount.toPlainString());
        createdPayload.put("bankCode", cleanBankCode == null ? "AUTO" : cleanBankCode);
        createdPayload.put("packageId", depositPackage == null ? "" : String.valueOf(depositPackage.getId()));
        createdPayload.put("promotionId", selectedPromotion == null ? "" : String.valueOf(selectedPromotion.getId()));
        logEvent(order, "ORDER_CREATED", createdPayload, true);

        return new PaymentCreationResult(
                buildPaymentUrl(order, cleanBankCode, config, request, mobileReturn),
                order,
                false
        );
    
    }

    @Transactional(readOnly = true)
    public List<DepositOrderEntity> findActivePendingOrders(Long userId) {
        if (userId == null) {
            return List.of();
        }
        LocalDateTime cutoff = LocalDateTime.now()
                .minusMinutes(DepositOrderLifecycleService.PAYMENT_WINDOW_MINUTES);
        return depositOrderRepository.findActivePendingOrders(userId, cutoff);
    }

    @Transactional
    public PaymentCreationResult resumePayment(Long userId,
                                               String orderCode,
                                               HttpServletRequest request,
                                               boolean mobileReturn) {
        depositOrderLifecycleService.expireStalePendingOrdersForUser(userId);
        DepositOrderEntity order = depositOrderRepository
                .findDetailedByUserIdAndOrderCode(userId, orderCode)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy lệnh nạp của bạn."));
        if (!"PENDING".equalsIgnoreCase(order.getStatus())) {
            throw new IllegalStateException("Lệnh nạp không còn ở trạng thái chờ thanh toán.");
        }
        PaymentGatewayConfigEntity config = getSandboxConfig();
        String bankCode = normalizeBankCode(order.getBankCode());
        Map<String, String> payload = new LinkedHashMap<>();
        payload.put("orderCode", order.getOrderCode());
        payload.put("reason", "USER_RESUMED_PENDING_ORDER");
        logEvent(order, "ORDER_RESUMED", payload, true);
        return new PaymentCreationResult(
                buildPaymentUrl(order, bankCode, config, request, mobileReturn), order, true);
    }

    @Transactional
    public void cancelPendingOrder(Long userId, String orderCode) {
        DepositOrderEntity order = depositOrderRepository
                .findDetailedByUserIdAndOrderCodeForUpdate(userId, orderCode)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy lệnh nạp của bạn."));
        if (!"PENDING".equalsIgnoreCase(order.getStatus())) {
            throw new IllegalStateException("Chỉ có thể hủy lệnh đang chờ thanh toán.");
        }
        order.setStatus("CANCELLED");
        order.setCompletedAt(LocalDateTime.now());
        depositOrderRepository.save(order);
        Map<String, String> payload = new LinkedHashMap<>();
        payload.put("orderCode", order.getOrderCode());
        payload.put("reason", "USER_CANCELLED");
        logEvent(order, "STATUS_CANCELLED", payload, true);
    }

    @Transactional
    public String createPaymentUrl(Long userId,
                                   Long packageId,
                                   BigDecimal customAmount,
                                   String bankCode,
                                   Long promotionId,
                                   HttpServletRequest request) {
        return createPayment(userId, packageId, customAmount, bankCode, promotionId, request).paymentUrl();
    }

    private String buildPaymentUrl(DepositOrderEntity order,
                                   String cleanBankCode,
                                   PaymentGatewayConfigEntity config,
                                   HttpServletRequest request,
                                   boolean mobileReturn) {
        LocalDateTime createdAt = order.getCreatedAt() == null ? LocalDateTime.now() : order.getCreatedAt();
        LocalDateTime expiresAt = createdAt.plusMinutes(DepositOrderLifecycleService.PAYMENT_WINDOW_MINUTES);
        LocalDateTime now = LocalDateTime.now();
        if (!expiresAt.isAfter(now)) {
            throw new IllegalStateException("Đơn nạp đã hết thời gian thanh toán. Vui lòng tạo lại đơn mới.");
        }

        String createDate = createdAt.format(VNPAY_DATE);
        String expireDate = expiresAt.format(VNPAY_DATE);
        String returnUrl = mobileReturn
                ? resolveAbsoluteUrl(null, request, "/payment/vnpay/mobile-return")
                : resolveAbsoluteUrl(config.getReturnUrl(), request, "/payment/vnpay/return");
        String ipAddr = resolveClientIp(request);

        Map<String, String> params = new LinkedHashMap<>();
        params.put("vnp_Version", "2.1.0");
        params.put("vnp_Command", "pay");
        params.put("vnp_TmnCode", config.getMerchantCode());
        params.put("vnp_Amount", order.getAmount().multiply(BigDecimal.valueOf(100)).toBigInteger().toString());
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

        if (result.signatureValid() && result.amountMatched() && result.order() != null) {
            if (result.success() && depositOrderLifecycleService.mayStillBeConfirmed(result.order().getStatus())) {
                // Fallback cho môi trường local khi IPN chưa public ra Internet.
                finalizeSuccessfulOrder(result.order(), params);
            } else if (result.success() && "SUCCESS".equalsIgnoreCase(result.order().getStatus())) {
                // Callback lặp lại được dùng như một lần retry an toàn cho phần thưởng khuyến mãi.
                publishPromotionSettlement(result.order());
            } else if (!result.success()) {
                // Local sandbox thường không gọi được IPN, vì vậy phải chốt FAILED ngay ở return URL.
                markFailedIfPending(result.order(), params);
            }
        }

        CallbackResult refreshed = analyzeCallback(params, config.getSecret());
        // Ghi event sau bước khóa/chốt đơn để tránh RETURN và IPN cùng giữ khóa FK rồi chờ nâng cấp khóa.
        logEvent(refreshed.order(), "USER_RETURN", params, refreshed.signatureValid());
        return refreshed;
    }

    @Transactional(readOnly = true)
    public CallbackResult inspectReturn(Map<String, String> params) {
        PaymentGatewayConfigEntity config = getSandboxConfig();
        return analyzeCallback(params, config.getSecret());
    }

    @Transactional
    public Map<String, String> handleIpn(Map<String, String> params) {
        PaymentGatewayConfigEntity config = getSandboxConfig();
        CallbackResult result = analyzeCallback(params, config.getSecret());

        Map<String, String> response = new LinkedHashMap<>();
        if (!result.signatureValid()) {
            logEvent(result.order(), "IPN_RECEIVED", params, false);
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
            logEvent(result.order(), "IPN_RECEIVED", params, true);
            response.put("RspCode", "04");
            response.put("Message", "Invalid amount");
            return response;
        }
        if (!result.success()) {
            markFailedIfPending(result.order(), params);
            logEvent(result.order(), "IPN_RECEIVED", params, true);
            response.put("RspCode", "00");
            response.put("Message", "Confirm failure");
            return response;
        }
        if (!depositOrderLifecycleService.mayStillBeConfirmed(result.order().getStatus())) {
            if ("SUCCESS".equalsIgnoreCase(result.order().getStatus())) {
                publishPromotionSettlement(result.order());
            }
            logEvent(result.order(), "IPN_RECEIVED", params, true);
            response.put("RspCode", "02");
            response.put("Message", "Order already confirmed");
            return response;
        }

        finalizeSuccessfulOrder(result.order(), params);
        logEvent(result.order(), "IPN_RECEIVED", params, true);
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

    private void finalizeSuccessfulOrder(DepositOrderEntity callbackOrder, Map<String, String> params) {
        if (callbackOrder == null || callbackOrder.getOrderCode() == null) {
            return;
        }

        // Khóa đơn và ví để RETURN/IPN đồng thời không thể cộng CHIP hai lần.
        DepositOrderEntity order = depositOrderRepository
                .findDetailedByOrderCodeForUpdate(callbackOrder.getOrderCode())
                .orElse(null);
        if (order == null) {
            return;
        }

        // Cho phép callback hợp lệ đến trễ khôi phục một đơn vừa bị đánh dấu EXPIRED.
        if (!depositOrderLifecycleService.mayStillBeConfirmed(order.getStatus())) {
            return;
        }

        long chipToAdd = calculateDepositChip(order);
        WalletEntity wallet = walletRepository.findByUserIdForUpdate(order.getUser().getId())
                .orElseThrow(() -> new IllegalStateException("Không tìm thấy ví của người dùng."));

        String depositIdem = "DEP_VNPAY_" + order.getOrderCode();
        boolean depositAlreadyCredited = walletLedgerEntryRepository.existsByIdempotencyKey(depositIdem)
                || walletLedgerEntryRepository.existsByTypeAndDirectionAndRefTypeAndRefId(
                        "DEPOSIT", "CREDIT", "DEPOSIT_ORDER", order.getId());
        if (!depositAlreadyCredited) {
            long balanceBefore = nvl(wallet.getAvailableBalance());
            long balanceAfter = safeAdd(balanceBefore, chipToAdd, "Số dư ví vượt giới hạn khi cộng tiền nạp.");
            wallet.setAvailableBalance(balanceAfter);
            wallet.setLifetimeEarned(safeAdd(
                    nvl(wallet.getLifetimeEarned()), chipToAdd,
                    "Tổng CHIP tích lũy vượt giới hạn khi cộng tiền nạp."));

            WalletLedgerEntryEntity ledger = new WalletLedgerEntryEntity();
            ledger.setWallet(wallet);
            ledger.setType("DEPOSIT");
            ledger.setDirection("CREDIT");
            ledger.setAmount(chipToAdd);
            ledger.setRefType("DEPOSIT_ORDER");
            ledger.setRefId(order.getId());
            ledger.setIdempotencyKey(depositIdem);
            ledger.setBalanceBefore(balanceBefore);
            ledger.setBalanceAfter(balanceAfter);
            ledger.setCreatedAt(LocalDateTime.now());
            walletLedgerEntryRepository.save(ledger);
        }

        order.setStatus("SUCCESS");
        order.setCompletedAt(LocalDateTime.now(ZoneOffset.UTC));
        order.setBankCode(trim(params.get("vnp_BankCode")));
        order.setVnpTransactionNo(trim(params.get("vnp_TransactionNo")));
        order.setPayDate(parseVnPayDate(params.get("vnp_PayDate")));
        depositOrderRepository.save(order);

        if (chipToAdd > 0L) {
            walletRepository.save(wallet);
        }
        logEvent(order, "STATUS_SUCCESS", params, true);

        // Phần thưởng khuyến mãi chạy SAU KHI transaction nạp gốc commit.
        // Nếu schema/rule khuyến mãi có lỗi thì tiền nạp và trạng thái SUCCESS vẫn không bị rollback.
        publishPromotionSettlement(order);
    }

    private void publishPromotionSettlement(DepositOrderEntity order) {
        if (order == null || order.getOrderCode() == null
                || order.getSelectedPromotion() == null
                || order.getSelectedPromotion().getId() == null) {
            return;
        }
        eventPublisher.publishEvent(new DepositSucceededEvent(order.getOrderCode()));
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

    private void markFailedIfPending(DepositOrderEntity callbackOrder, Map<String, String> params) {
        if (callbackOrder == null || callbackOrder.getOrderCode() == null) {
            return;
        }
        DepositOrderEntity order = depositOrderRepository
                .findDetailedByOrderCodeForUpdate(callbackOrder.getOrderCode())
                .orElse(null);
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
        try {
            amount.longValueExact();
        } catch (ArithmeticException ex) {
            throw new IllegalArgumentException("Số tiền nạp phải là số VND nguyên.");
        }
        if (amount.compareTo(BigDecimal.valueOf(20_000L)) < 0) {
            throw new IllegalArgumentException("Số tiền nạp tối thiểu là 20.000đ (20 CHIP).");
        }
        if (amount.compareTo(BigDecimal.valueOf(30_000_000L)) > 0) {
            throw new IllegalArgumentException("Số tiền nạp tối đa là 30.000.000đ (30.000 CHIP).");
        }
        if (amount.remainder(BigDecimal.valueOf(1_000L)).compareTo(BigDecimal.ZERO) != 0) {
            throw new IllegalArgumentException("Số tiền nạp phải là bội số của 1.000đ.");
        }
    }

    private long calculateDepositChip(DepositOrderEntity order) {
        DepositPackageEntity depositPackage = order.getDepositPackage();
        long baseChip = DepositChipCalculator.resolveBaseChip(
                order.getAmount(),
                depositPackage == null ? null : depositPackage.getChipAmount());
        long packageBonus = depositPackage == null ? 0L : nvl(depositPackage.getBonusChip());
        long paymentBonus = DepositChipCalculator.automaticBonusChip(baseChip);
        return baseChip + packageBonus + paymentBonus;
    }


    @Transactional
    public DepositOrderEntity findUserOrder(Long userId, String orderCode) {
        String normalized = orderCode == null ? "" : orderCode.trim();
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("Mã đơn nạp không hợp lệ.");
        }
        depositOrderLifecycleService.expireStalePendingOrdersForUser(userId);
        return depositOrderRepository.findDetailedByUserIdAndOrderCode(userId, normalized)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đơn nạp của tài khoản này."));
    }

    @Transactional(readOnly = true)
    public OrderChipBreakdown calculateOrderChipBreakdown(DepositOrderEntity order) {
        if (order == null) {
            return new OrderChipBreakdown(0L, 0L, 0L, 0L, 0L);
        }
        DepositPackageEntity depositPackage = order.getDepositPackage();
        long baseChip = DepositChipCalculator.resolveBaseChip(
                order.getAmount(),
                depositPackage == null ? null : depositPackage.getChipAmount());
        long packageBonus = depositPackage == null ? 0L : nvl(depositPackage.getBonusChip());
        long paymentBonus = DepositChipCalculator.automaticBonusChip(baseChip);
        long promotionBonus = promotionRewardService.previewSelectedDepositPromotionBonus(order);
        long totalChip = baseChip + packageBonus + paymentBonus + promotionBonus;
        return new OrderChipBreakdown(baseChip, packageBonus, paymentBonus, promotionBonus, totalChip);
    }

    private String generateOrderCode() {
        return "DEP" + System.currentTimeMillis() + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase(Locale.ROOT);
    }

    private String trim(String value) {
        return value == null ? null : value.trim();
    }

    private long safeAdd(long left, long right, String message) {
        try {
            return Math.addExact(left, right);
        } catch (ArithmeticException ex) {
            throw new IllegalStateException(message, ex);
        }
    }

    private long nvl(Long value) {
        return value == null ? 0L : value;
    }


    public record OrderChipBreakdown(long baseChip,
                                     long packageBonusChip,
                                     long paymentBonusChip,
                                     long promotionBonusChip,
                                     long totalChip) {
    }

    public record PaymentCreationResult(String paymentUrl,
                                        DepositOrderEntity order,
                                        boolean duplicate) {
    }

    public record CallbackResult(DepositOrderEntity order,
                                 boolean signatureValid,
                                 boolean success,
                                 boolean amountMatched,
                                 String responseCode) {
    }
}