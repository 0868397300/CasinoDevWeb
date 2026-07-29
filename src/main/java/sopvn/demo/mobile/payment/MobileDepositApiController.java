package sopvn.demo.mobile.payment;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import sopvn.demo.mobile.auth.MobileAuthException;
import sopvn.demo.mobile.auth.MobileAuthService;
import sopvn.demo.mobile.payment.dto.MobileDepositCreateRequest;
import sopvn.demo.mobile.payment.dto.MobileDepositCreateResponse;
import sopvn.demo.mobile.payment.dto.MobileDepositHistoryResponse;
import sopvn.demo.mobile.payment.dto.MobileDepositOrderResponse;
import sopvn.demo.mobile.payment.dto.MobileDepositOverviewResponse;
import sopvn.demo.mobile.payment.dto.MobileDepositPackageResponse;
import sopvn.demo.mobile.payment.dto.MobileDepositPromotionResponse;
import sopvn.demo.payment.entity.DepositOrderEntity;
import sopvn.demo.payment.entity.DepositPackageEntity;
import sopvn.demo.payment.repository.DepositOrderRepository;
import sopvn.demo.payment.repository.DepositPackageRepository;
import sopvn.demo.payment.service.ClientDepositService;
import sopvn.demo.payment.service.DepositOrderLifecycleService;
import sopvn.demo.payment.service.DepositChipCalculator;
import sopvn.demo.payment.service.DepositVipPointService;
import sopvn.demo.payment.service.WithdrawClientService;
import sopvn.demo.promo.service.PromotionPageService;
import sopvn.demo.promo.service.PromotionRewardService;
import sopvn.demo.promo.viewmodel.PromotionCardVm;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@RestController
@RequestMapping("/api/mobile/me/deposit")
public class MobileDepositApiController {

    private static final long EXCHANGE_RATE_VND_PER_CHIP = DepositChipCalculator.VND_PER_CHIP;
    private static final BigDecimal MIN_AMOUNT = BigDecimal.valueOf(20_000L);
    private static final BigDecimal MAX_AMOUNT = BigDecimal.valueOf(30_000_000L);
    private static final int RECENT_ORDER_LIMIT = 10;
    private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");

    private final MobileAuthService mobileAuthService;
    private final DepositPackageRepository depositPackageRepository;
    private final DepositOrderRepository depositOrderRepository;
    private final ClientDepositService clientDepositService;
    private final WithdrawClientService withdrawClientService;
    private final DepositOrderLifecycleService depositOrderLifecycleService;
    private final PromotionPageService promotionPageService;
    private final PromotionRewardService promotionRewardService;
    private final DepositVipPointService depositVipPointService;

    public MobileDepositApiController(
            MobileAuthService mobileAuthService,
            DepositPackageRepository depositPackageRepository,
            DepositOrderRepository depositOrderRepository,
            ClientDepositService clientDepositService,
            WithdrawClientService withdrawClientService,
            DepositOrderLifecycleService depositOrderLifecycleService,
            PromotionPageService promotionPageService,
            PromotionRewardService promotionRewardService,
            DepositVipPointService depositVipPointService
    ) {
        this.mobileAuthService = mobileAuthService;
        this.depositPackageRepository = depositPackageRepository;
        this.depositOrderRepository = depositOrderRepository;
        this.clientDepositService = clientDepositService;
        this.withdrawClientService = withdrawClientService;
        this.depositOrderLifecycleService = depositOrderLifecycleService;
        this.promotionPageService = promotionPageService;
        this.promotionRewardService = promotionRewardService;
        this.depositVipPointService = depositVipPointService;
    }

    /**
     * Mobile deposit screen data: active packages, selectable promotions, and
     * recent orders used to display processing statuses.
     */
    @GetMapping
    public MobileDepositOverviewResponse getOverview(
            @RequestHeader(value = "Authorization", required = false) String authorization
    ) {
        MobileAuthService.AccessClaims claims = mobileAuthService.validateAccessToken(authorization);
        depositOrderLifecycleService.expireStalePendingOrdersForUser(claims.userId());
        reconcileVipPoints(claims.userId());

        List<MobileDepositPackageResponse> packages = depositPackageRepository
                .findByIsActiveTrueOrderByPriceAmountAsc()
                .stream()
                .map(this::toPackageResponse)
                .toList();

        List<MobileDepositPromotionResponse> promotions = promotionPageService
                .getDepositPromotionCards(claims.userId())
                .stream()
                .map(this::toPromotionResponse)
                .toList();

        return new MobileDepositOverviewResponse(
                packages,
                promotions,
                findRecentOrders(claims.userId()),
                withdrawClientService.isBankLinked(claims.userId()),
                EXCHANGE_RATE_VND_PER_CHIP,
                MIN_AMOUNT,
                MAX_AMOUNT,
                DepositOrderLifecycleService.PAYMENT_WINDOW_MINUTES,
                "VNPAY",
                "SANDBOX"
        );
    }

    /**
     * Returns the statuses of recent orders. Flutter uses this endpoint to refresh or poll
     * after returning from VNPAY without reloading the entire screen.
     */
    @GetMapping("/orders")
    public Map<String, Object> getRecentOrders(
            @RequestHeader(value = "Authorization", required = false) String authorization
    ) {
        MobileAuthService.AccessClaims claims = mobileAuthService.validateAccessToken(authorization);
        depositOrderLifecycleService.expireStalePendingOrdersForUser(claims.userId());
        reconcileVipPoints(claims.userId());
        return Map.of("orders", findRecentOrders(claims.userId()));
    }

    /**
     * Mobile deposit history screen. Supports the three groups visible to users:
     * Statuses are returned according to the business workflow: PENDING, PROCESSING, COMPLETED,
     * FAILED, CANCELLED, and EXPIRED. SUCCESS in the database is mapped to COMPLETED for mobile.
     */
    @GetMapping("/history")
    public MobileDepositHistoryResponse getDepositHistory(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "ALL") String status,
            @RequestParam(defaultValue = "ALL") String period,
            @RequestParam(defaultValue = "") String dateFrom,
            @RequestParam(defaultValue = "") String dateTo
    ) {
        MobileAuthService.AccessClaims claims = mobileAuthService.validateAccessToken(authorization);
        depositOrderLifecycleService.expireStalePendingOrdersForUser(claims.userId());

        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(size, 50));
        String safeStatus = normalizeHistoryStatus(status);
        List<String> databaseStatuses = switch (safeStatus) {
            case "PENDING" -> List.of("PENDING");
            case "PROCESSING" -> List.of("PROCESSING");
            case "COMPLETED" -> List.of("SUCCESS", "COMPLETED");
            case "FAILED" -> List.of("FAILED");
            case "CANCELLED" -> List.of("CANCELLED");
            case "EXPIRED" -> List.of("EXPIRED");
            default -> List.of("PENDING", "PROCESSING", "SUCCESS", "COMPLETED", "FAILED", "CANCELLED", "EXPIRED");
        };

        DateRange dateRange = resolvePeriod(period, dateFrom, dateTo);
        Page<DepositOrderEntity> result = depositOrderRepository
                .findHistoryPageByUserIdAndStatusesAndCreatedAt(
                        claims.userId(),
                        databaseStatuses,
                        dateRange.fromAt(),
                        dateRange.toAtExclusive(),
                        PageRequest.of(safePage, safeSize)
                );

        return new MobileDepositHistoryResponse(
                result.getContent().stream().map(this::toOrderResponse).toList(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages(),
                result.hasNext(),
                safeStatus
        );
    }

    @GetMapping("/orders/{orderCode}")
    public MobileDepositOrderResponse getOrderStatus(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable String orderCode
    ) {
        MobileAuthService.AccessClaims claims = mobileAuthService.validateAccessToken(authorization);
        depositOrderLifecycleService.expireStalePendingOrdersForUser(claims.userId());
        DepositOrderEntity order = depositOrderRepository
                .findDetailedByUserIdAndOrderCode(claims.userId(), orderCode == null ? "" : orderCode.trim())
                .orElseThrow(() -> new IllegalArgumentException("No deposit order was found for this account."));
        if ("SUCCESS".equalsIgnoreCase(order.getStatus())
                || "COMPLETED".equalsIgnoreCase(order.getStatus())) {
            try {
                depositVipPointService.grantForSuccessfulOrder(order.getOrderCode());
            } catch (Exception ignored) {
                // Do not fail the order status endpoint only because the VIP configuration is missing.
            }
        }
        return toOrderResponse(order);
    }

    /**
     * Creates a VNPAY Sandbox order. When the user repeatedly selects the same package or
     * promotion within 15 minutes, the backend returns the existing PENDING order instead
     * of inserting a duplicate order.
     */
    @PostMapping("/vnpay/create")
    public MobileDepositCreateResponse createVnPayPayment(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody(required = false) MobileDepositCreateRequest body,
            HttpServletRequest request
    ) {
        MobileAuthService.AccessClaims claims = mobileAuthService.validateAccessToken(authorization);
        if (body == null) {
            throw new IllegalArgumentException("You have not selected a package or entered a deposit amount.");
        }

        boolean hasPackage = body.packageId() != null;
        boolean hasCustomAmount = body.amount() != null;
        if (hasPackage == hasCustomAmount) {
            throw new IllegalArgumentException("You may select either one deposit package or enter one custom amount.");
        }

        DepositPackageEntity requestedPackage = null;
        BigDecimal customAmount = null;
        if (hasPackage) {
            requestedPackage = depositPackageRepository.findById(body.packageId())
                    .filter(item -> Boolean.TRUE.equals(item.getIsActive()))
                    .orElseThrow(() -> new IllegalArgumentException(
                            "The deposit package does not exist or is no longer active."));
        } else {
            customAmount = body.amount();
        }

        String bankCode = normalizeBankCode(body.bankCode());
        ClientDepositService.PaymentCreationResult creation = clientDepositService.createMobilePayment(
                claims.userId(),
                requestedPackage == null ? null : requestedPackage.getId(),
                customAmount,
                bankCode,
                body.promotionId(),
                request
        );

        DepositOrderEntity order = creation.order();
        MobileDepositOrderResponse status = toOrderResponse(order);
        DepositPackageEntity resolvedPackage = order.getDepositPackage();
        BigDecimal paidAmount = order.getAmount();
        long chipAmount = DepositChipCalculator.resolveBaseChip(
                paidAmount, resolvedPackage == null ? null : resolvedPackage.getChipAmount());
        long packageBonusChip = resolvedPackage == null ? 0L : nvl(resolvedPackage.getBonusChip());
        long paymentBonusChip = DepositChipCalculator.automaticBonusChip(chipAmount);
        long promotionBonusChip = promotionRewardService.previewSelectedDepositPromotionBonus(order);
        long giftChip = packageBonusChip + paymentBonusChip + promotionBonusChip;
        String packageCode = resolvedPackage == null ? "CUSTOM" : resolvedPackage.getCode();
        String packageName = resolvedPackage == null ? "Custom deposit amount" : resolvedPackage.getName();
        Long packageId = resolvedPackage == null ? null : resolvedPackage.getId();
        String promotionName = order.getSelectedPromotion() == null ? null : order.getSelectedPromotion().getName();
        Long promotionId = order.getSelectedPromotion() == null ? null : order.getSelectedPromotion().getId();

        String message = creation.duplicate()
                ? "This deposit order is being processed. The system reused the existing order to prevent duplication."
                : "The deposit order has been created. Complete the payment on VNPAY within 15 minutes.";

        return new MobileDepositCreateResponse(
                creation.paymentUrl(),
                order.getId(),
                order.getOrderCode(),
                packageId,
                packageCode,
                packageName,
                paidAmount,
                chipAmount,
                packageBonusChip,
                paymentBonusChip,
                promotionBonusChip,
                giftChip,
                chipAmount + giftChip,
                bankCode,
                "VNPAY",
                promotionId,
                promotionName,
                status.status(),
                status.statusLabel(),
                status.statusMessage(),
                creation.duplicate(),
                status.createdAt(),
                status.expiresAt(),
                message
        );
    }


    /** Reopens the existing PENDING order on VNPAY without creating another record. */
    @PostMapping("/orders/{orderCode}/resume")
    public MobileDepositCreateResponse resumePendingOrder(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable String orderCode,
            HttpServletRequest request
    ) {
        MobileAuthService.AccessClaims claims = mobileAuthService.validateAccessToken(authorization);
        ClientDepositService.PaymentCreationResult creation = clientDepositService.resumePayment(
                claims.userId(), orderCode == null ? "" : orderCode.trim(), request, true);

        DepositOrderEntity order = creation.order();
        MobileDepositOrderResponse status = toOrderResponse(order);
        DepositPackageEntity resolvedPackage = order.getDepositPackage();
        BigDecimal paidAmount = order.getAmount();
        long chipAmount = DepositChipCalculator.resolveBaseChip(
                paidAmount, resolvedPackage == null ? null : resolvedPackage.getChipAmount());
        long packageBonusChip = resolvedPackage == null ? 0L : nvl(resolvedPackage.getBonusChip());
        long paymentBonusChip = DepositChipCalculator.automaticBonusChip(chipAmount);
        long promotionBonusChip = promotionRewardService.previewSelectedDepositPromotionBonus(order);
        long giftChip = packageBonusChip + paymentBonusChip + promotionBonusChip;

        return new MobileDepositCreateResponse(
                creation.paymentUrl(),
                order.getId(),
                order.getOrderCode(),
                resolvedPackage == null ? null : resolvedPackage.getId(),
                resolvedPackage == null ? "CUSTOM" : resolvedPackage.getCode(),
                resolvedPackage == null ? "Custom deposit amount" : resolvedPackage.getName(),
                paidAmount,
                chipAmount,
                packageBonusChip,
                paymentBonusChip,
                promotionBonusChip,
                giftChip,
                chipAmount + giftChip,
                order.getBankCode(),
                "VNPAY",
                order.getSelectedPromotion() == null ? null : order.getSelectedPromotion().getId(),
                order.getSelectedPromotion() == null ? null : order.getSelectedPromotion().getName(),
                status.status(),
                status.statusLabel(),
                status.statusMessage(),
                true,
                status.createdAt(),
                status.expiresAt(),
                "The pending deposit order has been reopened. Complete the payment before it expires."
        );
    }

    /** Allows the user to cancel an incorrectly entered order and create another one. */
    @PostMapping("/orders/{orderCode}/cancel")
    public MobileDepositOrderResponse cancelPendingOrder(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable String orderCode
    ) {
        MobileAuthService.AccessClaims claims = mobileAuthService.validateAccessToken(authorization);
        String normalized = orderCode == null ? "" : orderCode.trim();
        clientDepositService.cancelPendingOrder(claims.userId(), normalized);
        DepositOrderEntity order = depositOrderRepository
                .findDetailedByUserIdAndOrderCode(claims.userId(), normalized)
                .orElseThrow(() -> new IllegalArgumentException("No deposit order was found for this account."));
        return toOrderResponse(order);
    }

    private void reconcileVipPoints(Long userId) {
        if (userId == null) return;
        depositOrderRepository.findRecentByUserId(userId, PageRequest.of(0, 20))
                .stream()
                .filter(order -> "SUCCESS".equalsIgnoreCase(order.getStatus())
                        || "COMPLETED".equalsIgnoreCase(order.getStatus()))
                .forEach(order -> {
                    try {
                        depositVipPointService.grantForSuccessfulOrder(order.getOrderCode());
                    } catch (Exception ignored) {
                        // Do not block the deposit screen if the VIP configuration is missing.
                    }
                });
    }

    private List<MobileDepositOrderResponse> findRecentOrders(Long userId) {
        return depositOrderRepository
                .findRecentByUserId(userId, PageRequest.of(0, RECENT_ORDER_LIMIT))
                .stream()
                .map(this::toOrderResponse)
                .toList();
    }

    private MobileDepositPackageResponse toPackageResponse(DepositPackageEntity entity) {
        long chipAmount = DepositChipCalculator.resolveBaseChip(
                entity.getPriceAmount(), entity.getChipAmount());
        long bonusChip = nvl(entity.getBonusChip());
        long paymentBonusChip = DepositChipCalculator.automaticBonusChip(chipAmount);
        BigDecimal bonusPercent = chipAmount <= 0L
                ? BigDecimal.ZERO
                : BigDecimal.valueOf(bonusChip)
                .multiply(BigDecimal.valueOf(100L))
                .divide(BigDecimal.valueOf(chipAmount), 1, RoundingMode.HALF_UP);

        return new MobileDepositPackageResponse(
                entity.getId(),
                entity.getCode(),
                entity.getName(),
                entity.getPriceAmount(),
                chipAmount,
                bonusChip,
                paymentBonusChip,
                chipAmount + bonusChip + paymentBonusChip,
                bonusPercent,
                Boolean.TRUE.equals(entity.getIsActive())
        );
    }

    private MobileDepositPromotionResponse toPromotionResponse(PromotionCardVm card) {
        return new MobileDepositPromotionResponse(
                card.id,
                card.code,
                card.name,
                card.shortDescription,
                card.minAmount,
                card.bonusChip,
                card.bonusPercent,
                card.maxBonusChip,
                card.availableForUser,
                card.availabilityText
        );
    }

    private MobileDepositOrderResponse toOrderResponse(DepositOrderEntity order) {
        String status = normalizeStatus(order.getStatus());
        LocalDateTime createdAt = order.getCreatedAt();
        LocalDateTime expiresAt = createdAt == null
                ? null
                : createdAt.plusMinutes(DepositOrderLifecycleService.PAYMENT_WINDOW_MINUTES);
        long remainingSeconds = 0L;
        if ("PENDING".equals(status) && expiresAt != null) {
            remainingSeconds = Math.max(0L, Duration.between(LocalDateTime.now(), expiresAt).getSeconds());
        }

        return new MobileDepositOrderResponse(
                order.getId(),
                order.getOrderCode(),
                order.getAmount(),
                status,
                statusLabel(status),
                statusMessage(status),
                order.getGateway(),
                normalizeStoredBankCode(order.getBankCode()),
                order.getDepositPackage() == null ? null : order.getDepositPackage().getId(),
                order.getDepositPackage() == null ? null : order.getDepositPackage().getName(),
                order.getSelectedPromotion() == null ? null : order.getSelectedPromotion().getId(),
                order.getSelectedPromotion() == null ? null : order.getSelectedPromotion().getName(),
                createdAt,
                order.getCompletedAt(),
                expiresAt,
                remainingSeconds,
                "PENDING".equals(status)
        );
    }

    private String normalizeStatus(String raw) {
        String value = raw == null ? "PENDING" : raw.trim().toUpperCase(Locale.ROOT);
        return switch (value) {
            case "SUCCESS", "COMPLETED" -> "COMPLETED";
            case "PROCESSING", "FAILED", "EXPIRED", "CANCELLED" -> value;
            default -> "PENDING";
        };
    }

    private String statusLabel(String status) {
        return switch (status) {
            case "COMPLETED" -> "Deposit successful";
            case "PROCESSING" -> "Processing";
            case "FAILED" -> "Deposit failed";
            case "EXPIRED" -> "Expired";
            case "CANCELLED" -> "Cancelled";
            default -> "Pending payment";
        };
    }

    private String statusMessage(String status) {
        return switch (status) {
            case "COMPLETED" -> "VNPAY has confirmed the payment and the CHIP balance has been credited to the wallet.";
            case "PROCESSING" -> "The transaction is being reconciled by VNPAY and the system. The CHIP balance has not yet been credited.";
            case "FAILED" -> "The payment was unsuccessful or rejected by VNPAY.";
            case "EXPIRED" -> "The order exceeded the 15-minute payment window.";
            case "CANCELLED" -> "You cancelled this deposit order.";
            default -> "The order has been created and is awaiting payment on VNPAY.";
        };
    }

    private DateRange resolvePeriod(String period, String dateFrom, String dateTo) {
        LocalDate today = LocalDate.now(VIETNAM);
        String fromText = dateFrom == null ? "" : dateFrom.trim();
        String toText = dateTo == null ? "" : dateTo.trim();
        if (!fromText.isBlank() || !toText.isBlank()) {
            if (fromText.isBlank() || toText.isBlank()) {
                throw new IllegalArgumentException("Please select both the start date and end date.");
            }
            LocalDate from = parseDate(fromText, "Start date");
            LocalDate toInclusive = parseDate(toText, "End date");
            if (toInclusive.isBefore(from)) {
                throw new IllegalArgumentException("The end date cannot be earlier than the start date.");
            }
            if (toInclusive.isAfter(today)) {
                throw new IllegalArgumentException("The end date cannot be later than today.");
            }
            return new DateRange(from.atStartOfDay(), toInclusive.plusDays(1).atStartOfDay());
        }

        String value = period == null ? "ALL" : period.trim().toUpperCase(Locale.ROOT);
        return switch (value) {
            case "TODAY" -> new DateRange(today.atStartOfDay(), today.plusDays(1).atStartOfDay());
            case "YESTERDAY" -> new DateRange(today.minusDays(1).atStartOfDay(), today.atStartOfDay());
            case "7D" -> new DateRange(today.minusDays(6).atStartOfDay(), today.plusDays(1).atStartOfDay());
            case "30D" -> new DateRange(today.minusDays(29).atStartOfDay(), today.plusDays(1).atStartOfDay());
            case "MONTH" -> new DateRange(today.withDayOfMonth(1).atStartOfDay(), today.plusMonths(1).withDayOfMonth(1).atStartOfDay());
            case "YEAR" -> new DateRange(today.withDayOfYear(1).atStartOfDay(), today.plusYears(1).withDayOfYear(1).atStartOfDay());
            default -> new DateRange(null, null);
        };
    }

    private LocalDate parseDate(String value, String fieldLabel) {
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException(fieldLabel + " must use the yyyy-MM-dd format.");
        }
    }

    private record DateRange(LocalDateTime fromAt, LocalDateTime toAtExclusive) {
    }

    private String normalizeHistoryStatus(String raw) {
        String value = raw == null ? "ALL" : raw.trim().toUpperCase(Locale.ROOT);
        return switch (value) {
            case "PENDING", "PROCESSING", "COMPLETED", "FAILED", "CANCELLED", "EXPIRED" -> value;
            case "SUCCESS" -> "COMPLETED";
            default -> "ALL";
        };
    }

    private String normalizeStoredBankCode(String raw) {
        String value = raw == null ? "AUTO" : raw.trim().toUpperCase(Locale.ROOT);
        return value.isBlank() ? "AUTO" : value;
    }

    private String normalizeBankCode(String raw) {
        String value = raw == null ? "AUTO" : raw.trim().toUpperCase(Locale.ROOT);
        return switch (value) {
            case "VNBANK", "BANKING" -> "VNBANK";
            case "INTCARD", "INTERNATIONAL" -> "INTCARD";
            case "VNPAYQR", "QR", "AUTO", "" -> "AUTO";
            default -> "AUTO";
        };
    }

    private long nvl(Long value) {
        return value == null ? 0L : value;
    }

    private String safeMessage(Exception ex, String fallback) {
        String message = ex == null ? null : ex.getMessage();
        return message == null || message.isBlank() ? fallback : message;
    }

    @ExceptionHandler(MobileAuthException.class)
    public ResponseEntity<Map<String, Object>> handleMobileAuthException(MobileAuthException ex) {
        return ResponseEntity
                .status(HttpStatus.valueOf(ex.getStatusCode()))
                .body(Map.of("status", ex.getStatusCode(), "message", safeMessage(ex, "The login session is invalid.")));
    }

    @ExceptionHandler({IllegalArgumentException.class, IllegalStateException.class})
    public ResponseEntity<Map<String, Object>> handleBusinessException(RuntimeException ex) {
        return ResponseEntity
                .status(HttpStatus.UNPROCESSABLE_ENTITY)
                .body(Map.of("status", 422, "message", safeMessage(ex, "The deposit data is invalid.")));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleUnexpected(Exception ex) {
        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of(
                        "status", 500,
                        "message", "Unable to process the deposit request. Please try again."
                ));
    }
}