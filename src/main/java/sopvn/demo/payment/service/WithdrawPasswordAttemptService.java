package sopvn.demo.payment.service;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import sopvn.demo.core.entity.UserCredentialsEntity;
import sopvn.demo.core.repository.UserCredentialsRepository;
import sopvn.demo.payment.dto.WithdrawPasswordVerificationResult;

import java.time.LocalDateTime;

/**
 * Persists withdrawal-PIN attempts in an independent transaction. Therefore,
 * failed-attempt counters and temporary locks are not rolled back when the
 * withdrawal request itself is rejected.
 */
@Service
public class WithdrawPasswordAttemptService {

    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final int LOCK_MINUTES = 15;

    private final UserCredentialsRepository userCredentialsRepository;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public WithdrawPasswordAttemptService(UserCredentialsRepository userCredentialsRepository) {
        this.userCredentialsRepository = userCredentialsRepository;
    }

    @Transactional(
            transactionManager = "transactionManager",
            propagation = Propagation.REQUIRES_NEW
    )
    public WithdrawPasswordVerificationResult verify(long userId, String withdrawPassword) {
        UserCredentialsEntity credentials = userCredentialsRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new IllegalStateException(
                        "Không tìm thấy thông tin đăng nhập của người dùng."
                ));

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime lockedUntil = credentials.getWithdrawLockedUntil();

        if (lockedUntil != null && now.isBefore(lockedUntil)) {
            return new WithdrawPasswordVerificationResult(
                    false,
                    "Mật khẩu rút đang bị khóa tạm thời đến " + lockedUntil + "."
            );
        }

        if (lockedUntil != null) {
            credentials.setWithdrawLockedUntil(null);
            credentials.setWithdrawFailedAttempts(0);
        }

        String hash = credentials.getWithdrawPasswordHash();
        if (hash == null || hash.isBlank()) {
            userCredentialsRepository.save(credentials);
            return new WithdrawPasswordVerificationResult(false, "Bạn chưa cài mật khẩu rút 6 số.");
        }

        String normalizedPassword = normalize(withdrawPassword);
        if (normalizedPassword == null || !normalizedPassword.matches("\\d{6}")) {
            userCredentialsRepository.save(credentials);
            return new WithdrawPasswordVerificationResult(false, "Mật khẩu rút phải đúng 6 chữ số.");
        }

        if (!passwordEncoder.matches(normalizedPassword, hash)) {
            int failed = (credentials.getWithdrawFailedAttempts() == null
                    ? 0
                    : credentials.getWithdrawFailedAttempts()) + 1;

            if (failed >= MAX_FAILED_ATTEMPTS) {
                credentials.setWithdrawFailedAttempts(0);
                credentials.setWithdrawLockedUntil(now.plusMinutes(LOCK_MINUTES));
                userCredentialsRepository.saveAndFlush(credentials);
                return new WithdrawPasswordVerificationResult(
                        false,
                        "Bạn nhập sai quá nhiều lần. Mật khẩu rút đã bị khóa tạm thời "
                                + LOCK_MINUTES + " phút."
                );
            }

            credentials.setWithdrawFailedAttempts(failed);
            credentials.setWithdrawLockedUntil(null);
            userCredentialsRepository.saveAndFlush(credentials);
            return new WithdrawPasswordVerificationResult(
                    false,
                    "Mật khẩu rút không đúng. Còn " + (MAX_FAILED_ATTEMPTS - failed) + " lần thử."
            );
        }

        credentials.setWithdrawFailedAttempts(0);
        credentials.setWithdrawLockedUntil(null);
        userCredentialsRepository.saveAndFlush(credentials);
        return new WithdrawPasswordVerificationResult(true, "OK");
    }

    private String normalize(String value) {
        if (value == null) {
            return null;
        }
        String normalized = value.trim();
        return normalized.isEmpty() ? null : normalized;
    }
}
