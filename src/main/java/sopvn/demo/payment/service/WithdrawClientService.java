package sopvn.demo.payment.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.NoResultException;
import jakarta.persistence.PersistenceContext;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sopvn.demo.core.entity.UserCredentialsEntity;
import sopvn.demo.core.entity.UserEntity;
import sopvn.demo.core.repository.UserCredentialsRepository;
import sopvn.demo.core.repository.UserRepository;
import sopvn.demo.payment.dto.WithdrawPasswordVerificationResult;
import sopvn.demo.payment.entity.WithdrawChannelEntity;
import sopvn.demo.payment.entity.WithdrawRequestEntity;
import sopvn.demo.payment.repository.WithdrawChannelRepository;
import sopvn.demo.payment.repository.WithdrawRequestRepository;
import sopvn.demo.payment.viewmodel.WithdrawCenterVm;
import sopvn.demo.promo.entity.PromotionClaimEntity;
import sopvn.demo.promo.repository.PromotionClaimRepository;
import sopvn.demo.support.service.SupportNotificationService;
import sopvn.demo.wallet.entity.WalletEntity;
import sopvn.demo.wallet.entity.WalletHoldEntity;
import sopvn.demo.wallet.entity.WalletLedgerEntryEntity;
import sopvn.demo.wallet.repository.WalletHoldRepository;
import sopvn.demo.wallet.repository.WalletLedgerEntryRepository;
import sopvn.demo.wallet.repository.WalletRepository;

import java.sql.Timestamp;
import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

@Service
public class WithdrawClientService {

    public static final long MIN_WITHDRAW_AMOUNT_CHIP = 100L;
    public static final long MAX_WITHDRAW_AMOUNT_CHIP = 999_999L;

    private static final int MAX_WITHDRAW_FAILED_ATTEMPTS = 5;
    private static final int WITHDRAW_LOCK_MINUTES = 15;

    private final UserRepository userRepository;
    private final UserCredentialsRepository userCredentialsRepository;
    private final WalletRepository walletRepository;
    private final WithdrawChannelRepository withdrawChannelRepository;
    private final WithdrawRequestRepository withdrawRequestRepository;
    private final WalletHoldRepository walletHoldRepository;
    private final WalletLedgerEntryRepository walletLedgerEntryRepository;
    private final PromotionClaimRepository promotionClaimRepository;
    private final SupportNotificationService supportNotificationService;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @PersistenceContext(unitName = "core")
    private EntityManager coreEm;

    @PersistenceContext(unitName = "history")
    private EntityManager historyEm;

    public WithdrawClientService(UserRepository userRepository,
                                 UserCredentialsRepository userCredentialsRepository,
                                 WalletRepository walletRepository,
                                 WithdrawChannelRepository withdrawChannelRepository,
                                 WithdrawRequestRepository withdrawRequestRepository,
                                 WalletHoldRepository walletHoldRepository,
                                 WalletLedgerEntryRepository walletLedgerEntryRepository,
                                 PromotionClaimRepository promotionClaimRepository,
                                 SupportNotificationService supportNotificationService) {
        this.userRepository = userRepository;
        this.userCredentialsRepository = userCredentialsRepository;
        this.walletRepository = walletRepository;
        this.withdrawChannelRepository = withdrawChannelRepository;
        this.withdrawRequestRepository = withdrawRequestRepository;
        this.walletHoldRepository = walletHoldRepository;
        this.walletLedgerEntryRepository = walletLedgerEntryRepository;
        this.promotionClaimRepository = promotionClaimRepository;
        this.supportNotificationService = supportNotificationService;
    }

    @Transactional
    public WithdrawCenterVm build(long userId) {
        refreshWagerProgress(userId);

        UserEntity user = getUser(userId);
        normalizeStoredBankAccountName(user);
        UserCredentialsEntity credentials = getCredentials(userId);
        WalletEntity wallet = walletRepository.findByUserId(userId)
                .orElseThrow(() -> new IllegalStateException("Không tìm thấy ví của người dùng."));

        WithdrawCenterVm vm = new WithdrawCenterVm();
        vm.bankLinked = hasLinkedBank(user);
        vm.bankAccountNameLocked = user.getBankAccountNameLockedAt() != null;
        vm.bankAccountName = user.getBankAccountName();
        vm.bankCode = user.getBankCode();
        vm.bankName = user.getBankName();
        vm.bankAccountNo = user.getBankAccountNo();
        vm.bankLinkedAt = user.getBankLinkedAt();

        vm.withdrawPasswordSet = credentials.getWithdrawPasswordHash() != null && !credentials.getWithdrawPasswordHash().isBlank();
        vm.withdrawFailedAttempts = credentials.getWithdrawFailedAttempts() == null ? 0 : credentials.getWithdrawFailedAttempts();
        vm.withdrawLockedUntil = credentials.getWithdrawLockedUntil();

        vm.availableBalance = nvl(wallet.getAvailableBalance());
        vm.heldBalance = nvl(wallet.getHeldBalance());
        vm.pendingWithdrawCount = countOpenWithdrawRequests(userId);
        vm.minWithdrawAmount = MIN_WITHDRAW_AMOUNT_CHIP;
        vm.maxWithdrawAmount = MAX_WITHDRAW_AMOUNT_CHIP;
        vm.effectiveMaxWithdrawAmount = Math.min(vm.availableBalance, MAX_WITHDRAW_AMOUNT_CHIP);

        long[] wager = summarizeWager(userId);
        vm.totalRequiredWager = wager[0];
        vm.totalCurrentWager = wager[1];
        vm.remainingWager = Math.max(0L, vm.totalRequiredWager - vm.totalCurrentWager);
        vm.wageringCompleted = vm.remainingWager <= 0L;
        return vm;
    }

    @Transactional
    public void upsertBankInfo(long userId,
                               String bankAccountName,
                               String bankCode,
                               String bankName,
                               String bankAccountNo) {
        UserEntity user = getUser(userId);
        String normalizedName = normalizeBankAccountName(bankAccountName);
        String normalizedBankCode = normalize(bankCode);
        String normalizedBankName = normalize(bankName);
        String normalizedAccountNo = normalize(bankAccountNo);

        if (normalizedBankName == null) {
            throw new IllegalArgumentException("Bạn chưa nhập tên ngân hàng.");
        }
        if (normalizedAccountNo == null) {
            throw new IllegalArgumentException("Bạn chưa nhập số tài khoản ngân hàng.");
        }

        LocalDateTime now = LocalDateTime.now();
        if (user.getBankAccountNameLockedAt() == null || user.getBankAccountName() == null || user.getBankAccountName().isBlank()) {
            if (normalizedName == null) {
                throw new IllegalArgumentException("Lần đầu liên kết bạn phải nhập tên chủ tài khoản.");
            }
            user.setBankAccountName(normalizedName.toUpperCase(Locale.ROOT));
            user.setBankAccountNameLockedAt(now);
        } else {
            String lockedName = normalizeBankAccountName(user.getBankAccountName());
            if (!lockedName.equals(user.getBankAccountName())) {
                user.setBankAccountName(lockedName);
            }
            if (normalizedName != null && !lockedName.equals(normalizedName)) {
                throw new IllegalArgumentException("Tên chủ tài khoản đã khóa từ lần đầu. Bạn chỉ được đổi ngân hàng và số tài khoản.");
            }
        }

        user.setBankCode(normalizedBankCode);
        user.setBankName(normalizedBankName);
        user.setBankAccountNo(normalizedAccountNo);
        user.setBankLinkedAt(now);
        userRepository.save(user);
    }

    @Transactional
    public void upsertWithdrawPassword(long userId,
                                       String currentPassword,
                                       String newPassword,
                                       String confirmPassword) {
        UserCredentialsEntity credentials = getCredentials(userId);
        String normalizedCurrent = normalize(currentPassword);
        String normalizedNew = normalize(newPassword);
        String normalizedConfirm = normalize(confirmPassword);

        if (normalizedNew == null || !normalizedNew.matches("\\d{6}")) {
            throw new IllegalArgumentException("Mật khẩu rút phải đúng 6 chữ số.");
        }
        if (!normalizedNew.equals(normalizedConfirm)) {
            throw new IllegalArgumentException("Xác nhận mật khẩu rút không khớp.");
        }
        if (credentials.getWithdrawPasswordHash() != null && !credentials.getWithdrawPasswordHash().isBlank()) {
            if (normalizedCurrent == null || !passwordEncoder.matches(normalizedCurrent, credentials.getWithdrawPasswordHash())) {
                throw new IllegalArgumentException("Mật khẩu rút hiện tại không đúng.");
            }
        }

        credentials.setWithdrawPasswordHash(passwordEncoder.encode(normalizedNew));
        credentials.setWithdrawPasswordChangedAt(LocalDateTime.now());
        credentials.setWithdrawFailedAttempts(0);
        credentials.setWithdrawLockedUntil(null);
        userCredentialsRepository.save(credentials);
    }

    public void validateWithdrawAmount(Long amountChip) {
        long amount = amountChip == null ? 0L : amountChip;
        if (amount < MIN_WITHDRAW_AMOUNT_CHIP) {
            throw new IllegalArgumentException(
                    "Số CHIP rút tối thiểu là " + formatChip(MIN_WITHDRAW_AMOUNT_CHIP) + " CHIP."
            );
        }
        if (amount > MAX_WITHDRAW_AMOUNT_CHIP) {
            throw new IllegalArgumentException(
                    "Số CHIP rút tối đa mỗi lần là " + formatChip(MAX_WITHDRAW_AMOUNT_CHIP) + " CHIP."
            );
        }
    }

    @Transactional
    public Long createWithdrawRequest(long userId,
                                      Long amountChip,
                                      String withdrawPassword,
                                      String note) {
        UserEntity user = getUser(userId);
        WalletEntity wallet = walletRepository.findByUserId(userId)
                .orElseThrow(() -> new IllegalStateException("Không tìm thấy ví của người dùng."));

        if (!hasLinkedBank(user)) {
            throw new IllegalArgumentException("Bạn phải liên kết ngân hàng trước khi nạp hoặc rút.");
        }

        validateWithdrawAmount(amountChip);
        long amount = amountChip;
        if (countOpenWithdrawRequests(userId) > 0L) {
            throw new IllegalArgumentException("Bạn đang có lệnh rút chờ xử lý. Hoàn tất lệnh hiện tại rồi mới tạo lệnh mới.");
        }

        refreshWagerProgress(userId);
        long[] wager = summarizeWager(userId);
        long remainingWager = Math.max(0L, wager[0] - wager[1]);
        if (remainingWager > 0L) {
            throw new IllegalArgumentException("Bạn chưa đủ cược để rút. Còn thiếu " + remainingWager + " CHIP cược hợp lệ.");
        }

        WithdrawPasswordVerificationResult verification = verifyWithdrawPassword(userId, withdrawPassword);
        if (!verification.success()) {
            throw new IllegalArgumentException(verification.message());
        }

        if (nvl(wallet.getAvailableBalance()) < amount) {
            throw new IllegalArgumentException("Số dư khả dụng không đủ để tạo lệnh rút.");
        }

        WithdrawChannelEntity bankChannel = withdrawChannelRepository.findByCodeAndIsActiveTrue("BANK")
                .orElseThrow(() -> new IllegalStateException("Chưa seed payment.withdraw_channels code BANK."));

        wallet.setAvailableBalance(nvl(wallet.getAvailableBalance()) - amount);
        wallet.setHeldBalance(nvl(wallet.getHeldBalance()) + amount);
        walletRepository.save(wallet);

        WithdrawRequestEntity request = new WithdrawRequestEntity();
        request.setUser(user);
        request.setChannel(bankChannel);
        request.setAmountChip(amount);
        request.setStatus("PENDING_REVIEW");
        request.setNote(safeNote(note));
        request.setBankCode(user.getBankCode());
        request.setBankName(user.getBankName());
        request.setBankAccountNo(user.getBankAccountNo());
        request.setBankAccountName(user.getBankAccountName());
        request.setCreatedAt(LocalDateTime.now());
        withdrawRequestRepository.save(request);

        WalletHoldEntity hold = new WalletHoldEntity();
        hold.setWallet(wallet);
        hold.setHoldType("WITHDRAW");
        hold.setAmount(amount);
        hold.setStatus("HELD");
        hold.setRefType("WITHDRAW_REQUEST");
        hold.setRefId(request.getId());
        hold.setCreatedAt(LocalDateTime.now());
        walletHoldRepository.save(hold);

        String holdKey = "WD_HOLD_" + request.getId();
        if (!walletLedgerEntryRepository.existsByIdempotencyKey(holdKey)) {
            WalletLedgerEntryEntity ledger = new WalletLedgerEntryEntity();
            ledger.setWallet(wallet);
            ledger.setType("WITHDRAW_HOLD");
            ledger.setDirection("DEBIT");
            ledger.setAmount(amount);
            ledger.setRefType("WITHDRAW_REQUEST");
            ledger.setRefId(request.getId());
            ledger.setIdempotencyKey(holdKey);
            ledger.setCreatedAt(LocalDateTime.now());
            walletLedgerEntryRepository.save(ledger);
        }

        String bankSummary = buildBankSummary(user);
        String payload = "{\"withdrawRequestId\":" + request.getId() + ",\"userId\":" + userId + "}";
        supportNotificationService.notifyAdmins(
                "WITHDRAW_CREATED",
                "Có lệnh rút mới cần duyệt",
                "Người chơi " + user.getUsername() + " vừa tạo lệnh rút " + amount + " CHIP. Tài khoản nhận: " + bankSummary,
                payload
        );

        return request.getId();
    }

    @Transactional(readOnly = true)
    public boolean isBankLinked(long userId) {
        return hasLinkedBank(getUser(userId));
    }

    @Transactional(readOnly = true)
    public void ensureBankLinkedForDeposit(long userId) {
        UserEntity user = getUser(userId);
        if (!hasLinkedBank(user)) {
            throw new IllegalArgumentException("Bạn phải liên kết ngân hàng trước khi nạp hoặc rút.");
        }
    }

    @Transactional
    public void refreshWagerProgress(long userId) {
        List<PromotionClaimEntity> claims = promotionClaimRepository.findByUser_IdAndWageringStatusInOrderByClaimAtAsc(
                userId,
                List.of("LOCKED")
        );
        if (claims.isEmpty()) {
            return;
        }

        for (PromotionClaimEntity claim : claims) {
            long required = nvl(claim.getRequiredWager());
            if (required <= 0L) {
                claim.setCurrentWager(0L);
                claim.setWageringStatus("COMPLETED");
                continue;
            }
            long current = sumValidWagerSince(userId, claim.getClaimAt());
            claim.setCurrentWager(Math.min(current, required));
            claim.setWageringStatus(current >= required ? "COMPLETED" : "LOCKED");
        }
        promotionClaimRepository.saveAll(claims);
    }

    @Transactional(readOnly = true)
    public long[] summarizeWager(long userId) {
        List<PromotionClaimEntity> claims = promotionClaimRepository.findByUser_IdAndWageringStatusInOrderByClaimAtAsc(
                userId,
                List.of("LOCKED")
        );
        long required = 0L;
        long current = 0L;
        for (PromotionClaimEntity claim : claims) {
            required += nvl(claim.getRequiredWager());
            current += Math.min(nvl(claim.getCurrentWager()), nvl(claim.getRequiredWager()));
        }
        return new long[]{required, Math.min(current, required)};
    }

    @Transactional
    public WithdrawPasswordVerificationResult verifyWithdrawPassword(long userId, String withdrawPassword) {
        UserCredentialsEntity credentials = getCredentials(userId);
        LocalDateTime now = LocalDateTime.now();
        if (credentials.getWithdrawLockedUntil() != null && now.isBefore(credentials.getWithdrawLockedUntil())) {
            return new WithdrawPasswordVerificationResult(false,
                    "Mật khẩu rút đang bị khóa tạm thời đến " + credentials.getWithdrawLockedUntil() + ".");
        }

        String hash = credentials.getWithdrawPasswordHash();
        if (hash == null || hash.isBlank()) {
            return new WithdrawPasswordVerificationResult(false, "Bạn chưa cài mật khẩu rút 6 số.");
        }

        String normalizedPassword = normalize(withdrawPassword);
        if (normalizedPassword == null || !passwordEncoder.matches(normalizedPassword, hash)) {
            int failed = (credentials.getWithdrawFailedAttempts() == null ? 0 : credentials.getWithdrawFailedAttempts()) + 1;
            if (failed >= MAX_WITHDRAW_FAILED_ATTEMPTS) {
                credentials.setWithdrawFailedAttempts(0);
                credentials.setWithdrawLockedUntil(now.plusMinutes(WITHDRAW_LOCK_MINUTES));
                userCredentialsRepository.save(credentials);
                return new WithdrawPasswordVerificationResult(false,
                        "Bạn nhập sai quá nhiều lần. Mật khẩu rút đã bị khóa tạm thời " + WITHDRAW_LOCK_MINUTES + " phút.");
            }
            credentials.setWithdrawFailedAttempts(failed);
            credentials.setWithdrawLockedUntil(null);
            userCredentialsRepository.save(credentials);
            return new WithdrawPasswordVerificationResult(false,
                    "Mật khẩu rút không đúng. Còn " + (MAX_WITHDRAW_FAILED_ATTEMPTS - failed) + " lần thử.");
        }

        credentials.setWithdrawFailedAttempts(0);
        credentials.setWithdrawLockedUntil(null);
        userCredentialsRepository.save(credentials);
        return new WithdrawPasswordVerificationResult(true, "OK");
    }

    private long countOpenWithdrawRequests(long userId) {
        Object value = coreEm.createNativeQuery("""
                SELECT COUNT(1)
                FROM payment.withdraw_requests
                WHERE user_id = ?
                  AND status IN (N'PENDING_REVIEW', N'APPROVED')
                """)
                .setParameter(1, userId)
                .getSingleResult();
        return value == null ? 0L : ((Number) value).longValue();
    }

    private long sumValidWagerSince(long userId, LocalDateTime fromAt) {
        LocalDateTime start = fromAt == null ? LocalDateTime.of(2000, 1, 1, 0, 0) : fromAt;
        try {
            Object value = historyEm.createNativeQuery("""
                    SELECT ISNULL(SUM(total_stake), 0)
                    FROM game.bets
                    WHERE user_id = ?
                      AND placed_at >= ?
                      AND status IN (N'PLACED', N'SETTLED')
                    """)
                    .setParameter(1, userId)
                    .setParameter(2, Timestamp.valueOf(start))
                    .getSingleResult();
            return value == null ? 0L : ((Number) value).longValue();
        } catch (Exception ex) {
            return 0L;
        }
    }

    private UserEntity getUser(long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new IllegalStateException("Không tìm thấy người dùng."));
    }

    private UserCredentialsEntity getCredentials(long userId) {
        return userCredentialsRepository.findById(userId)
                .orElseThrow(() -> new IllegalStateException("Không tìm thấy thông tin đăng nhập của người dùng."));
    }

    private boolean hasLinkedBank(UserEntity user) {
        return user != null
                && notBlank(user.getBankAccountName())
                && notBlank(user.getBankName())
                && notBlank(user.getBankAccountNo());
    }

    private String buildBankSummary(UserEntity user) {
        String bankName = user.getBankName() == null ? "" : user.getBankName();
        String accountNo = user.getBankAccountNo() == null ? "" : user.getBankAccountNo();
        String accountName = user.getBankAccountName() == null ? "" : user.getBankAccountName();
        return bankName + " | " + accountNo + " | " + accountName;
    }


    private void normalizeStoredBankAccountName(UserEntity user) {
        if (user == null || !notBlank(user.getBankAccountName())) {
            return;
        }
        try {
            String currentName = user.getBankAccountName().trim();
            String asciiName = normalizeBankAccountName(currentName);
            if (!asciiName.equals(currentName)) {
                user.setBankAccountName(asciiName);
                userRepository.save(user);
            }
        } catch (IllegalArgumentException ignored) {
            // Dữ liệu cũ không hợp lệ vẫn được hiển thị để người dùng liên hệ hỗ trợ.
        }
    }

    private String normalizeBankAccountName(String value) {
        String normalized = normalize(value);
        if (normalized == null) {
            return null;
        }

        normalized = normalized
                .replace('Đ', 'D')
                .replace('đ', 'd');
        normalized = Normalizer.normalize(normalized, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .replaceAll("\\s+", " ")
                .trim()
                .toUpperCase(Locale.ROOT);

        if (normalized.length() < 2 || normalized.length() > 120) {
            throw new IllegalArgumentException("Tên chủ tài khoản phải có từ 2 đến 120 ký tự.");
        }
        if (!normalized.matches("[A-Z]+(?: [A-Z]+)*")) {
            throw new IllegalArgumentException("Tên chủ tài khoản chỉ được chứa chữ cái và khoảng trắng, không nhập số hoặc ký tự đặc biệt.");
        }
        return normalized;
    }

    private String safeNote(String note) {
        String normalized = normalize(note);
        if (normalized == null) {
            return null;
        }
        return normalized.length() <= 400 ? normalized : normalized.substring(0, 400);
    }

    private String normalize(String value) {
        if (value == null) {
            return null;
        }
        String normalized = value.trim();
        return normalized.isEmpty() ? null : normalized;
    }

    private boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }

    private String formatChip(long value) {
        return String.format(Locale.US, "%,d", value).replace(',', '.');
    }

    private long nvl(Long value) {
        return value == null ? 0L : value;
    }

    private LocalDateTime toLocalDateTime(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof LocalDateTime ldt) {
            return ldt;
        }
        if (value instanceof Timestamp ts) {
            return ts.toLocalDateTime();
        }
        return null;
    }
}
