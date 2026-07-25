package sopvn.demo.core.service;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import sopvn.demo.core.entity.OtpRequestEntity;
import sopvn.demo.core.entity.UserEntity;
import sopvn.demo.core.repository.OtpRequestRepository;
import sopvn.demo.core.repository.UserRepository;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.UUID;

@Service
public class OtpService {

    public static final String CHANNEL_EMAIL = "EMAIL";
    public static final String CHANNEL_SMS = "SMS";

    public static final String PURPOSE_PASSWORD = "PASSWORD";
    public static final String PURPOSE_WITHDRAW = "WITHDRAW";
    public static final String PURPOSE_RESET_PASSWORD = "RESET_PASSWORD";
    public static final String PURPOSE_LINK_BANK = "LINK_BANK";
    public static final String PURPOSE_LEGACY = "LEGACY";

    public static final long LARGE_WITHDRAW_THRESHOLD_CHIP = 5000L;

    private static final int OTP_EXPIRE_MINUTES = 5;
    private static final int OTP_RESEND_SECONDS = 60;
    private static final int MAX_VERIFY_ATTEMPTS = 5;

    private final OtpRequestRepository otpRequestRepository;
    private final UserRepository userRepository;
    private final OtpDeliveryService otpDeliveryService;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private final SecureRandom random = new SecureRandom();

    public OtpService(
            OtpRequestRepository otpRequestRepository,
            UserRepository userRepository,
            OtpDeliveryService otpDeliveryService
    ) {
        this.otpRequestRepository = otpRequestRepository;
        this.userRepository = userRepository;
        this.otpDeliveryService = otpDeliveryService;
    }

    @Transactional(transactionManager = "transactionManager")
    public OtpSendResult sendOtp(Long userId, String preferredChannel, String purpose) {
        if (userId == null) {
            throw new IllegalArgumentException("Bạn chưa đăng nhập.");
        }

        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản."));

        String channel = resolveChannel(user, preferredChannel);
        String normalizedPurpose = normalizePurpose(purpose);
        String purposeText = purposeText(normalizedPurpose);
        LocalDateTime now = LocalDateTime.now();

        otpRequestRepository.consumePending(userId, channel, normalizedPurpose, now);

        String otp = generateOtp();
        OtpRequestEntity entity = new OtpRequestEntity();
        entity.setUser(user);
        entity.setChannel(channel);
        entity.setPurpose(normalizedPurpose);
        entity.setOtpHash(passwordEncoder.encode(otp));
        entity.setAttemptCount(0);
        entity.setExpiresAt(now.plusMinutes(OTP_EXPIRE_MINUTES));
        entity.setConsumedAt(null);
        entity.setCreatedAt(now);
        otpRequestRepository.saveAndFlush(entity);

        OtpDeliveryService.DeliveryResult delivery =
                otpDeliveryService.send(user, channel, otp, purposeText);

        return new OtpSendResult(
                entity.getId(),
                channel,
                entity.getExpiresAt(),
                now.plusSeconds(OTP_RESEND_SECONDS),
                delivery.message(),
                delivery.devCode()
        );
    }

    @Transactional(
            transactionManager = "transactionManager",
            propagation = Propagation.REQUIRES_NEW,
            noRollbackFor = IllegalArgumentException.class
    )
    public void verifyAndConsume(
            Long userId,
            String preferredChannel,
            String purpose,
            String otpCode
    ) {
        verifyAndConsumeInternal(userId, null, preferredChannel, purpose, otpCode);
    }

    @Transactional(
            transactionManager = "transactionManager",
            propagation = Propagation.REQUIRES_NEW,
            noRollbackFor = IllegalArgumentException.class
    )
    public void verifyAndConsume(
            Long userId,
            UUID requestId,
            String preferredChannel,
            String purpose,
            String otpCode
    ) {
        verifyAndConsumeInternal(userId, requestId, preferredChannel, purpose, otpCode);
    }

    private void verifyAndConsumeInternal(
            Long userId,
            UUID requestId,
            String preferredChannel,
            String purpose,
            String otpCode
    ) {
        if (userId == null) {
            throw new IllegalArgumentException("Bạn chưa đăng nhập.");
        }

        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản."));

        String channel = resolveChannel(user, preferredChannel);
        String normalizedPurpose = normalizePurpose(purpose);
        String code = otpCode == null ? "" : otpCode.trim();

        if (!code.matches("\\d{6}")) {
            throw new IllegalArgumentException("OTP phải đúng 6 chữ số.");
        }

        LocalDateTime now = LocalDateTime.now();
        OtpRequestEntity entity = requestId == null
                ? otpRequestRepository
                .findTopByUser_IdAndChannelAndPurposeAndConsumedAtIsNullAndExpiresAtAfterOrderByCreatedAtDesc(
                        userId,
                        channel,
                        normalizedPurpose,
                        now
                )
                .orElseThrow(() -> new IllegalArgumentException(
                        "OTP không tồn tại hoặc đã hết hạn. Vui lòng gửi lại OTP mới."
                ))
                : otpRequestRepository
                .findByIdAndUser_IdAndChannelAndPurposeAndConsumedAtIsNullAndExpiresAtAfter(
                        requestId,
                        userId,
                        channel,
                        normalizedPurpose,
                        now
                )
                .orElseThrow(() -> new IllegalArgumentException(
                        "Yêu cầu OTP không hợp lệ, đã dùng hoặc đã hết hạn."
                ));

        if (!passwordEncoder.matches(code, entity.getOtpHash())) {
            int failed = (entity.getAttemptCount() == null ? 0 : entity.getAttemptCount()) + 1;
            entity.setAttemptCount(failed);
            if (failed >= MAX_VERIFY_ATTEMPTS) {
                entity.setConsumedAt(now);
                otpRequestRepository.saveAndFlush(entity);
                throw new IllegalArgumentException(
                        "Bạn đã nhập sai OTP quá nhiều lần. Vui lòng gửi OTP mới."
                );
            }
            otpRequestRepository.saveAndFlush(entity);
            throw new IllegalArgumentException(
                    "OTP không đúng. Còn " + (MAX_VERIFY_ATTEMPTS - failed) + " lần thử."
            );
        }

        entity.setConsumedAt(now);
        otpRequestRepository.saveAndFlush(entity);
    }

    public boolean isLargeWithdraw(Long amountChip) {
        return amountChip != null && amountChip >= LARGE_WITHDRAW_THRESHOLD_CHIP;
    }

    private String resolveChannel(UserEntity user, String preferredChannel) {
        String channel = preferredChannel == null
                ? ""
                : preferredChannel.trim().toUpperCase(Locale.ROOT);

        if (CHANNEL_EMAIL.equals(channel)) {
            if (user.getEmail() == null || user.getEmail().isBlank()) {
                throw new IllegalArgumentException("Tài khoản chưa có email.");
            }
            return CHANNEL_EMAIL;
        }

        if (CHANNEL_SMS.equals(channel)) {
            if (user.getPhone() == null || user.getPhone().isBlank()) {
                throw new IllegalArgumentException("Tài khoản chưa có số điện thoại.");
            }
            return CHANNEL_SMS;
        }

        if (user.getEmail() != null && !user.getEmail().isBlank()) {
            return CHANNEL_EMAIL;
        }

        if (user.getPhone() != null && !user.getPhone().isBlank()) {
            return CHANNEL_SMS;
        }

        throw new IllegalArgumentException(
                "Tài khoản chưa có email hoặc số điện thoại để nhận OTP."
        );
    }

    private String normalizePurpose(String purpose) {
        String normalized = purpose == null
                ? ""
                : purpose.trim().toUpperCase(Locale.ROOT);

        return switch (normalized) {
            case PURPOSE_PASSWORD,
                 PURPOSE_WITHDRAW,
                 PURPOSE_RESET_PASSWORD,
                 PURPOSE_LINK_BANK,
                 PURPOSE_LEGACY -> normalized;
            default -> PURPOSE_LEGACY;
        };
    }

    private String purposeText(String purpose) {
        return switch (purpose) {
            case PURPOSE_PASSWORD -> "Đổi mật khẩu đăng nhập";
            case PURPOSE_WITHDRAW -> "Rút tiền lớn";
            case PURPOSE_RESET_PASSWORD -> "Đặt lại mật khẩu";
            case PURPOSE_LINK_BANK -> "Liên kết ngân hàng";
            default -> "Xác minh tài khoản";
        };
    }

    private String generateOtp() {
        int value = 100000 + random.nextInt(900000);
        return String.valueOf(value);
    }

    public record OtpSendResult(
            UUID requestId,
            String channel,
            LocalDateTime expiresAt,
            LocalDateTime resendAvailableAt,
            String message,
            String devCode
    ) {
    }
}
