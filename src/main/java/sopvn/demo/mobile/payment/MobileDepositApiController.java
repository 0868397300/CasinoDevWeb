package sopvn.demo.mobile.payment;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import sopvn.demo.mobile.auth.MobileAuthException;
import sopvn.demo.mobile.auth.MobileAuthService;
import sopvn.demo.mobile.payment.dto.MobileDepositCreateRequest;
import sopvn.demo.mobile.payment.dto.MobileDepositCreateResponse;
import sopvn.demo.mobile.payment.dto.MobileDepositOverviewResponse;
import sopvn.demo.mobile.payment.dto.MobileDepositPackageResponse;
import sopvn.demo.payment.entity.DepositPackageEntity;
import sopvn.demo.payment.repository.DepositPackageRepository;
import sopvn.demo.payment.service.ClientDepositService;
import sopvn.demo.payment.service.WithdrawClientService;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@RestController
@RequestMapping("/api/mobile/me/deposit")
public class MobileDepositApiController {

    private static final long EXCHANGE_RATE_VND_PER_CHIP = 1_000L;
    private static final BigDecimal MIN_AMOUNT = BigDecimal.valueOf(50_000L);
    private static final BigDecimal MAX_AMOUNT = BigDecimal.valueOf(300_000_000L);

    private final MobileAuthService mobileAuthService;
    private final DepositPackageRepository depositPackageRepository;
    private final ClientDepositService clientDepositService;
    private final WithdrawClientService withdrawClientService;

    public MobileDepositApiController(
            MobileAuthService mobileAuthService,
            DepositPackageRepository depositPackageRepository,
            ClientDepositService clientDepositService,
            WithdrawClientService withdrawClientService
    ) {
        this.mobileAuthService = mobileAuthService;
        this.depositPackageRepository = depositPackageRepository;
        this.clientDepositService = clientDepositService;
        this.withdrawClientService = withdrawClientService;
    }

    /**
     * Dữ liệu màn hình nạp tiền mobile.
     *
     * Chỉ trả gói is_active = 1 và luôn sắp xếp theo price_amount tăng dần.
     * totalChip được tính ở backend để Flutter không phải tự suy đoán nghiệp vụ.
     */
    @GetMapping
    public MobileDepositOverviewResponse getOverview(
            @RequestHeader(value = "Authorization", required = false) String authorization
    ) {
        MobileAuthService.AccessClaims claims = mobileAuthService.validateAccessToken(authorization);
        List<MobileDepositPackageResponse> packages = depositPackageRepository
                .findByIsActiveTrueOrderByPriceAmountAsc()
                .stream()
                .map(this::toResponse)
                .toList();

        return new MobileDepositOverviewResponse(
                packages,
                withdrawClientService.isBankLinked(claims.userId()),
                EXCHANGE_RATE_VND_PER_CHIP,
                MIN_AMOUNT,
                MAX_AMOUNT,
                "VNPAY",
                "SANDBOX"
        );
    }

    /**
     * Tạo đơn nạp từ đúng gói đang active và trả URL VNPAY để app mở bằng trình duyệt.
     */
    @PostMapping("/vnpay/create")
    public MobileDepositCreateResponse createVnPayPayment(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody(required = false) MobileDepositCreateRequest body,
            HttpServletRequest request
    ) {
        MobileAuthService.AccessClaims claims = mobileAuthService.validateAccessToken(authorization);
        if (body == null || body.packageId() == null) {
            throw new IllegalArgumentException("Bạn chưa chọn gói nạp.");
        }

        DepositPackageEntity depositPackage = depositPackageRepository.findById(body.packageId())
                .filter(item -> Boolean.TRUE.equals(item.getIsActive()))
                .orElseThrow(() -> new IllegalArgumentException("Gói nạp không tồn tại hoặc đã ngừng hoạt động."));

        String bankCode = normalizeBankCode(body.bankCode());
        String paymentUrl = clientDepositService.createPaymentUrl(
                claims.userId(),
                depositPackage.getId(),
                null,
                bankCode,
                null,
                request
        );

        long chipAmount = nvl(depositPackage.getChipAmount());
        long bonusChip = nvl(depositPackage.getBonusChip());
        return new MobileDepositCreateResponse(
                paymentUrl,
                depositPackage.getId(),
                depositPackage.getCode(),
                depositPackage.getName(),
                depositPackage.getPriceAmount(),
                chipAmount,
                bonusChip,
                chipAmount + bonusChip,
                bankCode,
                "VNPAY",
                "PENDING",
                "Đơn nạp đã được tạo. Hoàn tất thanh toán trên VNPAY trong 15 phút."
        );
    }

    private MobileDepositPackageResponse toResponse(DepositPackageEntity entity) {
        long chipAmount = nvl(entity.getChipAmount());
        long bonusChip = nvl(entity.getBonusChip());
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
                chipAmount + bonusChip,
                bonusPercent,
                Boolean.TRUE.equals(entity.getIsActive())
        );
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
                .body(Map.of("status", ex.getStatusCode(), "message", safeMessage(ex, "Phiên đăng nhập không hợp lệ.")));
    }

    @ExceptionHandler({IllegalArgumentException.class, IllegalStateException.class})
    public ResponseEntity<Map<String, Object>> handleBusinessException(RuntimeException ex) {
        return ResponseEntity
                .status(HttpStatus.UNPROCESSABLE_ENTITY)
                .body(Map.of("status", 422, "message", safeMessage(ex, "Dữ liệu nạp tiền chưa hợp lệ.")));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleUnexpected(Exception ex) {
        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of(
                        "status", 500,
                        "message", "Không thể xử lý yêu cầu nạp tiền. Vui lòng thử lại."
                ));
    }
}
