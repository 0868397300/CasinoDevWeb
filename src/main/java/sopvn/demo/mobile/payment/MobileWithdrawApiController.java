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
import sopvn.demo.mobile.payment.dto.MobileOtpSendResponse;
import sopvn.demo.mobile.payment.dto.MobileWithdrawOverviewResponse;
import sopvn.demo.mobile.payment.dto.MobileWithdrawRequestResponse;
import sopvn.demo.payment.entity.WithdrawRequestEntity;
import sopvn.demo.core.service.OtpService;
import sopvn.demo.payment.repository.WithdrawRequestRepository;
import sopvn.demo.payment.service.WithdrawClientService;
import sopvn.demo.payment.viewmodel.WithdrawCenterVm;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Map;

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
        if (body == null || body.get("amountChip") == null) {
            throw new IllegalArgumentException("Bạn chưa nhập số CHIP cần rút.");
        }

        Long amountChip;
        try {
            amountChip = Long.valueOf(String.valueOf(body.get("amountChip")));
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Số CHIP rút không hợp lệ.");
        }

        if (!otpService.isLargeWithdraw(amountChip)) {
            throw new IllegalArgumentException("Lệnh rút dưới 5.000 CHIP không cần OTP.");
        }

        withdrawClientService.validateWithdrawPreconditions(claims.userId(), amountChip);
        String channel = body.get("otpChannel") == null
                ? OtpService.CHANNEL_EMAIL
                : String.valueOf(body.get("otpChannel"));
        OtpService.OtpSendResult result = otpService.sendOtp(
                claims.userId(), channel, OtpService.PURPOSE_WITHDRAW
        );

        return new MobileOtpSendResponse(
                result.requestId(),
                result.channel(),
                result.expiresAt(),
                result.resendAvailableAt(),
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
            throw new IllegalArgumentException("Bạn chưa nhập thông tin lệnh rút.");
        }

        Long requestId = withdrawClientService.createWithdrawRequestWithOtp(
                claims.userId(),
                body.amountChip(),
                body.withdrawPassword(),
                body.otpRequestId(),
                body.otpCode(),
                body.otpChannel(),
                body.note()
        );
        WithdrawRequestEntity entity = withdrawRequestRepository.findById(requestId)
                .orElseThrow(() -> new IllegalStateException("Lệnh rút đã tạo nhưng không thể tải lại dữ liệu."));

        return new MobileWithdrawCreateResponse(
                true,
                "Đã tạo lệnh rút #" + requestId + ". Số CHIP đã được chuyển sang số dư đang giữ để chờ duyệt.",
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
                throw new IllegalArgumentException("Vui lòng chọn đủ ngày bắt đầu và ngày kết thúc.");
            }
            LocalDate from = parseDate(fromText, "Ngày bắt đầu");
            LocalDate toInclusive = parseDate(toText, "Ngày kết thúc");
            if (toInclusive.isBefore(from)) {
                throw new IllegalArgumentException("Ngày kết thúc không được trước ngày bắt đầu.");
            }
            if (toInclusive.isAfter(today)) {
                throw new IllegalArgumentException("Ngày kết thúc không được lớn hơn hôm nay.");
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
            throw new IllegalArgumentException(fieldLabel + " không đúng định dạng yyyy-MM-dd.");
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
            case "PENDING_REVIEW" -> "Chờ duyệt";
            case "APPROVED" -> "Đang chuyển khoản";
            case "PAID" -> "Đã thanh toán";
            case "REJECTED" -> "Đã từ chối";
            case "FAILED" -> "Thanh toán thất bại";
            default -> "Không xác định";
        };
    }

    private String statusMessage(String status) {
        return switch (status) {
            case "PENDING_REVIEW" -> "Lệnh đang chờ quản trị viên kiểm tra.";
            case "APPROVED" -> "Lệnh đã được duyệt và đang chờ xác nhận chuyển khoản ngân hàng.";
            case "PAID" -> "Chuyển khoản đã hoàn tất. Số CHIP giữ đã được tiêu thụ.";
            case "REJECTED" -> "Lệnh không được xử lý; CHIP giữ đã hoặc sẽ được hoàn về số dư khả dụng.";
            case "FAILED" -> "Khâu chuyển khoản gặp lỗi; hệ thống hoàn lại CHIP về ví.";
            default -> "Trạng thái lệnh rút chưa xác định.";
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
                        ? "Không thể xử lý lệnh rút lúc này."
                        : ex.getMessage()
        ));
    }
}
