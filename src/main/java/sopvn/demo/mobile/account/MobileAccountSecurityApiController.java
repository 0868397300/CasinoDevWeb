package sopvn.demo.mobile.account;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import sopvn.demo.client.service.BankAccountService;
import sopvn.demo.client.viewmodel.BankAccountVm;
import sopvn.demo.client.viewmodel.BankOptionVm;
import sopvn.demo.core.entity.UserCredentialsEntity;
import sopvn.demo.core.repository.UserCredentialsRepository;
import sopvn.demo.mobile.account.dto.MobileActionResponse;
import sopvn.demo.mobile.account.dto.MobileBankOptionResponse;
import sopvn.demo.mobile.account.dto.MobileBankOverviewResponse;
import sopvn.demo.mobile.account.dto.MobileBankSaveRequest;
import sopvn.demo.mobile.account.dto.MobileTransactionPasswordStatusResponse;
import sopvn.demo.mobile.account.dto.MobileTransactionPasswordUpdateRequest;
import sopvn.demo.mobile.auth.MobileAuthException;
import sopvn.demo.mobile.auth.MobileAuthService;
import sopvn.demo.payment.service.WithdrawClientService;

import java.util.Map;

/**
 * Mobile APIs cho quản lý ngân hàng và mật khẩu giao dịch 6 số.
 *
 * Mật khẩu giao dịch dùng chung cột withdraw_password_hash hiện có. Nạp tiền
 * VNPAY vẫn được chính VNPAY xác thực; PIN này bảo vệ thao tác rút CHIP.
 */
@RestController
@RequestMapping("/api/mobile/me")
public class MobileAccountSecurityApiController {

    private final MobileAuthService mobileAuthService;
    private final BankAccountService bankAccountService;
    private final WithdrawClientService withdrawClientService;
    private final UserCredentialsRepository userCredentialsRepository;

    public MobileAccountSecurityApiController(
            MobileAuthService mobileAuthService,
            BankAccountService bankAccountService,
            WithdrawClientService withdrawClientService,
            UserCredentialsRepository userCredentialsRepository
    ) {
        this.mobileAuthService = mobileAuthService;
        this.bankAccountService = bankAccountService;
        this.withdrawClientService = withdrawClientService;
        this.userCredentialsRepository = userCredentialsRepository;
    }

    @GetMapping("/bank")
    public MobileBankOverviewResponse getBank(
            @RequestHeader(value = "Authorization", required = false) String authorization
    ) {
        MobileAuthService.AccessClaims claims = mobileAuthService.validateAccessToken(authorization);
        return toBankResponse(bankAccountService.build(claims.userId()));
    }

    @PostMapping("/bank")
    public MobileActionResponse saveBank(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody(required = false) MobileBankSaveRequest body
    ) {
        MobileAuthService.AccessClaims claims = mobileAuthService.validateAccessToken(authorization);
        if (body == null) {
            throw new IllegalArgumentException("Bạn chưa nhập thông tin ngân hàng.");
        }

        BankOptionVm selectedBank = bankAccountService.getSupportedBanks().stream()
                .filter(item -> item.getCode().equalsIgnoreCase(safe(body.bankCode())))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Ngân hàng không hợp lệ hoặc chưa được hỗ trợ."));

        // Dùng service rút hiện có để tên chủ tài khoản được chuẩn hóa KHÔNG DẤU,
        // viết hoa và khóa sau lần liên kết đầu tiên.
        withdrawClientService.upsertBankInfo(
                claims.userId(),
                body.bankAccountName(),
                selectedBank.getCode(),
                selectedBank.getName(),
                body.bankAccountNo()
        );

        return new MobileActionResponse(true, "Đã lưu tài khoản ngân hàng.");
    }

    @GetMapping("/transaction-password")
    public MobileTransactionPasswordStatusResponse getTransactionPasswordStatus(
            @RequestHeader(value = "Authorization", required = false) String authorization
    ) {
        MobileAuthService.AccessClaims claims = mobileAuthService.validateAccessToken(authorization);
        UserCredentialsEntity credentials = userCredentialsRepository.findById(claims.userId())
                .orElseThrow(() -> new IllegalStateException("Không tìm thấy thông tin đăng nhập của tài khoản."));
        return toPasswordStatus(credentials);
    }

    @PostMapping("/transaction-password")
    public MobileActionResponse updateTransactionPassword(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody(required = false) MobileTransactionPasswordUpdateRequest body
    ) {
        MobileAuthService.AccessClaims claims = mobileAuthService.validateAccessToken(authorization);
        if (body == null) {
            throw new IllegalArgumentException("Bạn chưa nhập mật khẩu giao dịch.");
        }

        withdrawClientService.upsertWithdrawPassword(
                claims.userId(),
                body.currentPassword(),
                body.newPassword(),
                body.confirmPassword()
        );
        return new MobileActionResponse(
                true,
                "Đã cập nhật mật khẩu giao dịch 6 số. Mật khẩu này dùng để xác nhận lệnh rút."
        );
    }

    private MobileBankOverviewResponse toBankResponse(BankAccountVm vm) {
        return new MobileBankOverviewResponse(
                vm.isLinked(),
                vm.isAccountNameLocked(),
                vm.getBankCode(),
                vm.getBankName(),
                vm.getBankAccountNo(),
                vm.getMaskedBankAccountNo(),
                vm.getBankAccountName(),
                vm.getBankLinkedAt(),
                vm.getPendingDepositCount(),
                vm.getPendingWithdrawCount(),
                vm.getLastDepositAt(),
                vm.getLastWithdrawAt(),
                vm.getBankOptions().stream()
                        .map(option -> new MobileBankOptionResponse(
                                option.getCode(),
                                option.getName(),
                                option.getShortName()
                        ))
                        .toList()
        );
    }

    private MobileTransactionPasswordStatusResponse toPasswordStatus(UserCredentialsEntity credentials) {
        String hash = credentials.getWithdrawPasswordHash();
        return new MobileTransactionPasswordStatusResponse(
                hash != null && !hash.isBlank(),
                credentials.getWithdrawPasswordChangedAt(),
                credentials.getWithdrawFailedAttempts() == null ? 0 : credentials.getWithdrawFailedAttempts(),
                credentials.getWithdrawLockedUntil(),
                "Mật khẩu giao dịch dùng để xác nhận lệnh rút. Thanh toán nạp tiền được xác thực tại VNPAY."
        );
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
                        ? "Không thể xử lý yêu cầu tài khoản lúc này."
                        : ex.getMessage()
        ));
    }
}
