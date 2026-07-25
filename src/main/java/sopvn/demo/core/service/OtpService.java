package sopvn.demo.core.service;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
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
    public static final long LARGE_WITHDRAW_THRESHOLD_CHIP = 5_000L;

    private static final int OTP_EXPIRE_MINUTES = 5;
    private static final int OTP_RESEND_SECONDS = 60;
    private static final int MAX_ATTEMPTS = 5;

    private final OtpRequestRepository otpRequestRepository;
    private final UserRepository userRepository;
    private final OtpDeliveryService otpDeliveryService;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private final SecureRandom random = new SecureRandom();

    public OtpService(OtpRequestRepository otpRequestRepository,
                      UserRepository userRepository,
                      OtpDeliveryService otpDeliveryService) {
        this.otpRequestRepository = otpRequestRepository;
        this.userRepository = userRepository;
        this.otpDeliveryService = otpDeliveryService;
    }

    @Transactional
    public OtpSendResult sendOtp(Long userId, String preferredChannel, String purpose) {
        if (userId == null) throw new IllegalArgumentException("Bạn chưa đăng nhập.");

        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản."));

        String channel = resolveChannel(user, preferredChannel);
        String normalizedPurpose = normalizePurpose(purpose);
        LocalDateTime now = LocalDateTime.now();

        otpRequestRepository
                .findTopByUser_IdAndChannelAndPurposeAndConsumedAtIsNullAndExpiresAtAfterOrderByCreatedAtDesc(
                        userId, channel, normalizedPurpose, now)
                .ifPresent(current -> {
                    LocalDateTime resendAt = current.getCreatedAt().plusSeconds(OTP_RESEND_SECONDS);
                    if (now.isBefore(resendAt)) {
                        long seconds = Math.max(1, java.time.Duration.between(now, resendAt).getSeconds());
                        throw new IllegalArgumentException("Vui lòng chờ " + seconds + " giây trước khi gửi lại OTP.");
                    }
                });

        otpRequestRepository.consumePending(userId, channel, normalizedPurpose, now);

        String otp = generateOtp();
        OtpRequestEntity entity = new OtpRequestEntity();
        entity.setUser(user);
        entity.setChannel(channel);
        entity.setPurpose(normalizedPurpose);
        entity.setOtpHash(passwordEncoder.encode(otp));
        entity.setExpiresAt(now.plusMinutes(OTP_EXPIRE_MINUTES));
        entity.setConsumedAt(null);
        entity.setAttemptCount(0);
        entity.setCreatedAt(now);
        otpRequestRepository.save(entity);

        OtpDeliveryService.DeliveryResult delivery =
                otpDeliveryService.send(user, channel, otp, purposeText(normalizedPurpose));

        return new OtpSendResult(
                entity.getId(), channel, normalizedPurpose,
                entity.getExpiresAt(), now.plusSeconds(OTP_RESEND_SECONDS),
                delivery.message(), delivery.devCode());
    }

    @Transactional
    public void verifyAndConsume(Long userId, String preferredChannel, String purpose, String otpCode) {
        verifyAndConsume(userId, preferredChannel, purpose, null, otpCode);
    }

    @Transactional
    public void verifyAndConsume(Long userId, String preferredChannel, String purpose,
                                 UUID requestId, String otpCode) {
        if (userId == null) throw new IllegalArgumentException("Bạn chưa đăng nhập.");

        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản."));

        String channel = resolveChannel(user, preferredChannel);
        String normalizedPurpose = normalizePurpose(purpose);
        String code = otpCode == null ? "" : otpCode.trim();
        if (!code.matches("\\d{6}")) {
            throw new IllegalArgumentException("OTP phải đúng 6 chữ số.");
        }

        LocalDateTime now = LocalDateTime.now();
        OtpRequestEntity entity;
        if (requestId != null) {
            entity = otpRequestRepository.findById(requestId)
                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy yêu cầu OTP."));
            if (!entity.getUser().getId().equals(userId)
                    || !channel.equals(entity.getChannel())
                    || !normalizedPurpose.equals(entity.getPurpose())) {
                throw new IllegalArgumentException("OTP không thuộc yêu cầu xác minh này.");
            }
            if (entity.getConsumedAt() != null) {
                throw new IllegalArgumentException("OTP đã được sử dụng.");
            }
            if (!entity.getExpiresAt().isAfter(now)) {
                throw new IllegalArgumentException("OTP đã hết hạn. Vui lòng gửi lại OTP mới.");
            }
        } else {
            entity = otpRequestRepository
                    .findTopByUser_IdAndChannelAndPurposeAndConsumedAtIsNullAndExpiresAtAfterOrderByCreatedAtDesc(
                            userId, channel, normalizedPurpose, now)
                    .orElseThrow(() -> new IllegalArgumentException(
                            "OTP không tồn tại, đã dùng hoặc đã hết hạn. Vui lòng gửi lại OTP mới."));
        }

        int attempts = entity.getAttemptCount() == null ? 0 : entity.getAttemptCount();
        if (attempts >= MAX_ATTEMPTS) {
            entity.setConsumedAt(now);
            otpRequestRepository.save(entity);
            throw new IllegalArgumentException("OTP đã bị khóa do nhập sai quá 5 lần.");
        }

        if (!passwordEncoder.matches(code, entity.getOtpHash())) {
            attempts++;
            entity.setAttemptCount(attempts);
            if (attempts >= MAX_ATTEMPTS) entity.setConsumedAt(now);
            otpRequestRepository.save(entity);
            int remaining = Math.max(0, MAX_ATTEMPTS - attempts);
            throw new IllegalArgumentException(remaining == 0
                    ? "OTP đã bị khóa do nhập sai quá 5 lần."
                    : "OTP không đúng. Bạn còn " + remaining + " lần thử.");
        }

        entity.setConsumedAt(now);
        otpRequestRepository.save(entity);
    }

    public boolean isLargeWithdraw(Long amountChip) {
        return amountChip != null && amountChip >= LARGE_WITHDRAW_THRESHOLD_CHIP;
    }

    private String resolveChannel(UserEntity user, String preferredChannel) {
        String channel = preferredChannel == null ? "" : preferredChannel.trim().toUpperCase(Locale.ROOT);
        if (CHANNEL_EMAIL.equals(channel)) {
            if (user.getEmail() == null || user.getEmail().isBlank())
                throw new IllegalArgumentException("Tài khoản chưa có email.");
            return CHANNEL_EMAIL;
        }
        if (CHANNEL_SMS.equals(channel)) {
            if (user.getPhone() == null || user.getPhone().isBlank())
                throw new IllegalArgumentException("Tài khoản chưa có số điện thoại.");
            return CHANNEL_SMS;
        }
        if (user.getEmail() != null && !user.getEmail().isBlank()) return CHANNEL_EMAIL;
        if (user.getPhone() != null && !user.getPhone().isBlank()) return CHANNEL_SMS;
        throw new IllegalArgumentException("Tài khoản chưa có email hoặc số điện thoại để nhận OTP.");
    }

    private String normalizePurpose(String purpose) {
        String normalized = purpose == null ? "" : purpose.trim().toUpperCase(Locale.ROOT);
        if (!PURPOSE_PASSWORD.equals(normalized) && !PURPOSE_WITHDRAW.equals(normalized)) {
            throw new IllegalArgumentException("Mục đích OTP không hợp lệ.");
        }
        return normalized;
    }

    private String purposeText(String purpose) {
        return PURPOSE_PASSWORD.equals(purpose) ? "Đổi mật khẩu đăng nhập" : "Rút tiền từ 5.000 CHIP";
    }

    private String generateOtp() {
        return String.valueOf(100000 + random.nextInt(900000));
    }

    public record OtpSendResult(
            UUID requestId,
            String channel,
            String purpose,
            LocalDateTime expiresAt,
            LocalDateTime resendAvailableAt,
            String message,
            String devCode
    ) {}
}
