package sopvn.demo.mobile.payment;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import sopvn.demo.mobile.auth.MobileAuthException;
import sopvn.demo.mobile.auth.MobileAuthService;
import sopvn.demo.mobile.payment.dto.MobileWithdrawCreateRequest;
import sopvn.demo.mobile.payment.dto.MobileWithdrawCreateResponse;
import sopvn.demo.mobile.payment.dto.MobileWithdrawHistoryResponse;
import sopvn.demo.mobile.payment.dto.MobileWithdrawOverviewResponse;
import sopvn.demo.mobile.payment.dto.MobileWithdrawRequestResponse;
import sopvn.demo.mobile.payment.dto.MobileOtpSendResponse;
import sopvn.demo.payment.entity.WithdrawRequestEntity;
import sopvn.demo.payment.repository.WithdrawRequestRepository;
import sopvn.demo.payment.service.WithdrawClientService;
import sopvn.demo.payment.viewmodel.WithdrawCenterVm;
import sopvn.demo.core.service.OtpService;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/mobile/me/withdraw")
public class MobileWithdrawApiController {

    private static final int RECENT_LIMIT = 10;
    private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");

    private final MobileAuthService mobileAuthService;
    private final WithdrawClientService withdrawClientService;
    private final WithdrawRequestRepository withdrawRequestRepository;
    private final OtpService otpService;

    public MobileWithdrawApiController(
            MobileAuthService mobileAuthService,
            WithdrawClientService withdrawClientService,
            WithdrawRequestRepository withdrawRequestRepository,
            OtpService otpService
    ) {
        this.mobileAuthService = mobileAuthService;
        this.withdrawClientService = withdrawClientService;
        this.withdrawRequestRepository = withdrawRequestRepository;
        this.otpService = otpService;
    }

    @GetMapping
    public MobileWithdrawOverviewResponse getOverview(
            @RequestHeader(value = "Authorization", required = false) String authorization
    ) {
        MobileAuthService.AccessClaims claims = mobileAuthService.validateAccessToken(authorization);
        WithdrawCenterVm vm = withdrawClientService.build(claims.userId());
        List<MobileWithdrawRequestResponse> recent = withdrawRequestRepository
                .findTop10ByUser_IdOrderByCreatedAtDesc(claims.userId())
                .stream()
                .limit(RECENT_LIMIT)
                .map(this::toRequestResponse)
                .toList();
        return toOverview(vm, recent);
    }

    @GetMapping("/history")
    public MobileWithdrawHistoryResponse getHistory(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "ALL") String status,
            @RequestParam(defaultValue = "ALL") String period,
            @RequestParam(defaultValue = "") String dateFrom,
            @RequestParam(defaultValue = "") String dateTo
    ) {
        MobileAuthService.AccessClaims claims = mobileAuthService.validateAccessToken(authorization);
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(size, 50));
        String safeStatus = normalizeStatusFilter(status);
        List<String> databaseStatuses = databaseStatuses(safeStatus);

        DateRange dateRange = resolvePeriod(period, dateFrom, dateTo);
        Page<WithdrawRequestEntity> result = withdrawRequestRepository
                .findHistoryPageByUserAndStatusesAndCreatedAt(
                        claims.userId(),
                        databaseStatuses,
                        dateRange.fromAt(),
                        dateRange.toAtExclusive(),
                        PageRequest.of(safePage, safeSize)
                );

        return new MobileWithdrawHistoryResponse(
                result.getContent().stream().map(this::toRequestResponse).toList(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages(),
                result.hasNext(),
                safeStatus
        );
    }

    @PostMapping("/send-otp")
    public MobileOtpSendResponse sendWithdrawOtp(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody(required = false) Map<String, Object> body
    ) {
        MobileAuthService.AccessClaims claims = mobileAuthService.validateAccessToken(authorization);
        Long amountChip = body == null ? null : asLong(body.get("amountChip"));
        String channel = body == null ? null : safeObject(body.get("otpChannel"));

        withdrawClientService.validateWithdrawPreconditions(claims.userId(), amountChip);
        if (!otpService.isLargeWithdraw(amountChip)) {
            throw new IllegalArgumentException(
                    "Withdrawals below " + OtpService.LARGE_WITHDRAW_THRESHOLD_CHIP
                            + " CHIP do not require an OTP."
            );
        }

        OtpService.OtpSendResult result = otpService.sendOtp(
                claims.userId(),
                channel,
                OtpService.PURPOSE_WITHDRAW
        );
        LocalDateTime resendAvailableAt = LocalDateTime.now().plusSeconds(60);
        return new MobileOtpSendResponse(
                UUID.randomUUID(),
                result.channel(),
                result.expiresAt(),
                resendAvailableAt,
                result.message(),
                result.devCode()
        );
    }

    @PostMapping
    public MobileWithdrawCreateResponse create(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody(required = false) MobileWithdrawCreateRequest body
    ) {
        MobileAuthService.AccessClaims claims = mobileAuthService.validateAccessToken(authorization);
        if (body == null) {
            throw new IllegalArgumentException("You have not entered the withdrawal request information.");
        }

        withdrawClientService.validateWithdrawPreconditions(claims.userId(), body.amountChip());
        if (otpService.isLargeWithdraw(body.amountChip())) {
            if (body.otpCode() == null || body.otpCode().isBlank()) {
                throw new IllegalArgumentException("You must enter the OTP before creating the withdrawal request.");
            }
            otpService.verifyAndConsume(
                    claims.userId(),
                    body.otpChannel(),
                    OtpService.PURPOSE_WITHDRAW,
                    body.otpCode()
            );
        }

        Long requestId = withdrawClientService.createWithdrawRequest(
                claims.userId(),
                body.amountChip(),
                body.withdrawPassword(),
                body.note()
        );
        WithdrawRequestEntity entity = withdrawRequestRepository.findById(requestId)
                .orElseThrow(() -> new IllegalStateException(
                        "The withdrawal request was created, but its data could not be reloaded."
                ));

        return new MobileWithdrawCreateResponse(
                true,
                "Withdrawal request #" + requestId
                        + " has been created. The CHIP amount has been moved to the held balance for approval.",
                requestId,
                toRequestResponse(entity)
        );
    }

    private MobileWithdrawOverviewResponse toOverview(
            WithdrawCenterVm vm,
            List<MobileWithdrawRequestResponse> recent
    ) {
        return new MobileWithdrawOverviewResponse(
                vm.bankLinked,
                vm.bankAccountNameLocked,
                vm.bankAccountName,
                vm.bankCode,
                vm.bankName,
                maskAccountNo(vm.bankAccountNo),
                vm.bankLinkedAt,
                vm.withdrawPasswordSet,
                vm.withdrawFailedAttempts == null ? 0 : vm.withdrawFailedAttempts,
                vm.withdrawLockedUntil,
                vm.availableBalance,
                vm.heldBalance,
                vm.pendingWithdrawCount,
                vm.vipCode,
                vm.vipLevel,
                vm.dailyWithdrawLimit,
                vm.todayWithdrawCount,
                vm.remainingWithdrawCount,
                vm.dailyWithdrawLimitReached,
                vm.minWithdrawAmount,
                vm.maxWithdrawAmount,
                vm.effectiveMaxWithdrawAmount,
                vm.depositRequiredWager,
                vm.depositCurrentWager,
                vm.depositRemainingWager,
                vm.promotionRequiredWager,
                vm.promotionCurrentWager,
                vm.promotionRemainingWager,
                vm.totalRequiredWager,
                vm.totalCurrentWager,
                vm.remainingWager,
                vm.wageringCompleted,
                recent
        );
    }

    private MobileWithdrawRequestResponse toRequestResponse(WithdrawRequestEntity entity) {
        String rawStatus = safe(entity.getStatus()).toUpperCase(Locale.ROOT);
        String mobileStatus = mobileStatus(rawStatus);
        return new MobileWithdrawRequestResponse(
                entity.getId(),
                entity.getAmountChip(),
                mobileStatus,
                statusLabel(rawStatus),
                statusMessage(rawStatus),
                entity.getNote(),
                entity.getBankCode(),
                entity.getBankName(),
                maskAccountNo(entity.getBankAccountNo()),
                entity.getBankAccountName(),
                entity.getCreatedAt(),
                entity.getDecidedAt(),
                "PENDING_REVIEW".equals(rawStatus) || "APPROVED".equals(rawStatus)
        );
    }

    private DateRange resolvePeriod(String period, String dateFrom, String dateTo) {
        LocalDate today = LocalDate.now(VIETNAM);
        String fromText = safe(dateFrom);
        String toText = safe(dateTo);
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

        String value = safe(period).toUpperCase(Locale.ROOT);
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

    private record DateRange(LocalDateTime fromAt, LocalDateTime toAtExclusive) {}

    private String normalizeStatusFilter(String status) {
        String normalized = safe(status).toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "PENDING", "PROCESSING", "COMPLETED", "FAILED" -> normalized;
            default -> "ALL";
        };
    }

    private List<String> databaseStatuses(String filter) {
        return switch (filter) {
            case "PENDING" -> List.of("PENDING_REVIEW");
            case "PROCESSING" -> List.of("APPROVED");
            case "COMPLETED" -> List.of("PAID");
            case "FAILED" -> List.of("REJECTED", "FAILED");
            default -> List.of("PENDING_REVIEW", "APPROVED", "PAID", "REJECTED", "FAILED");
        };
    }

    private String mobileStatus(String status) {
        return switch (status) {
            case "PENDING_REVIEW" -> "PENDING";
            case "APPROVED" -> "PROCESSING";
            case "PAID" -> "COMPLETED";
            case "REJECTED", "FAILED" -> "FAILED";
            default -> status;
        };
    }

    private String statusLabel(String status) {
        return switch (status) {
            case "PENDING_REVIEW" -> "Pending approval";
            case "APPROVED" -> "Bank transfer in progress";
            case "PAID" -> "Paid";
            case "REJECTED" -> "Rejected";
            case "FAILED" -> "Payment failed";
            default -> "Unknown";
        };
    }

    private String statusMessage(String status) {
        return switch (status) {
            case "PENDING_REVIEW" -> "The request is awaiting administrator review.";
            case "APPROVED" -> "The request has been approved and is awaiting bank transfer confirmation.";
            case "PAID" -> "The bank transfer has been completed. The held CHIP amount has been consumed.";
            case "REJECTED" -> "The request was not processed. The held CHIP amount has been or will be returned to the available balance.";
            case "FAILED" -> "The bank transfer failed. The system has refunded the CHIP amount to the wallet.";
            default -> "The withdrawal request status is unknown.";
        };
    }

    private String maskAccountNo(String accountNo) {
        String value = safe(accountNo);
        if (value.isEmpty()) {
            return "";
        }
        if (value.length() <= 4) {
            return "****" + value;
        }
        return "****" + value.substring(value.length() - 4);
    }

    private Long asLong(Object value) {
        if (value == null) return null;
        if (value instanceof Number number) return number.longValue();
        try {
            return Long.parseLong(value.toString().trim());
        } catch (Exception ex) {
            throw new IllegalArgumentException("The withdrawal CHIP amount is invalid.");
        }
    }

    private String safeObject(Object value) {
        return value == null ? "" : value.toString().trim();
    }

    private String safe(String value) {
        return value == null ? "" : value.trim();
    }

    @ExceptionHandler(MobileAuthException.class)
    public ResponseEntity<Map<String, Object>> handleMobileAuthException(MobileAuthException ex) {
        return ResponseEntity.status(ex.getStatusCode()).body(Map.of(
                "status", ex.getStatusCode(),
                "message", ex.getMessage()
        ));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> handleBadRequest(IllegalArgumentException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of(
                "status", HttpStatus.BAD_REQUEST.value(),
                "message", ex.getMessage()
        ));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleUnexpected(Exception ex) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of(
                "status", HttpStatus.INTERNAL_SERVER_ERROR.value(),
                "message", ex.getMessage() == null || ex.getMessage().isBlank()
                        ? "Unable to process the withdrawal request at this time."
                        : ex.getMessage()
        ));
    }
}