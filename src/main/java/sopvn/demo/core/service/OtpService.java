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

@Service
public class OtpService {

    public static final String CHANNEL_EMAIL = "EMAIL";
    public static final String CHANNEL_SMS = "SMS";

    public static final String PURPOSE_PASSWORD = "PASSWORD";
    public static final String PURPOSE_WITHDRAW = "WITHDRAW";
    public static final String PURPOSE_LINK_BANK = "LINK_BANK";

    public static final long LARGE_WITHDRAW_THRESHOLD_CHIP = 5000L;
    private static final int OTP_EXPIRE_MINUTES = 5;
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

        otpRequestRepository.consumePending(userId, channel, normalizedPurpose, now);
        String otp = generateOtp();

        OtpRequestEntity entity = new OtpRequestEntity();
        entity.setUser(user);
        entity.setChannel(channel);
        entity.setPurpose(normalizedPurpose);
        entity.setAttemptCount(0);
        entity.setOtpHash(passwordEncoder.encode(otp));
        entity.setExpiresAt(now.plusMinutes(OTP_EXPIRE_MINUTES));
        entity.setConsumedAt(null);
        entity.setCreatedAt(now);
        otpRequestRepository.save(entity);

        // Chỉ gửi mã xác minh. Tuyệt đối không đổi password_hash khi gửi OTP.
        OtpDeliveryService.DeliveryResult delivery = otpDeliveryService.send(
                user, channel, otp, purposeText(normalizedPurpose));
        return new OtpSendResult(channel, delivery.devCode(), entity.getExpiresAt(), delivery.message());
    }

    @Transactional
    public void verifyAndConsume(Long userId,
                                 String preferredChannel,
                                 String purpose,
                                 String otpCode) {
        if (userId == null) throw new IllegalArgumentException("Bạn chưa đăng nhập.");
        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản."));
        String channel = resolveChannel(user, preferredChannel);
        String normalizedPurpose = normalizePurpose(purpose);
        String code = otpCode == null ? "" : otpCode.trim();
        if (!code.matches("\\d{6}")) throw new IllegalArgumentException("OTP phải đúng 6 chữ số.");

        LocalDateTime now = LocalDateTime.now();
        OtpRequestEntity entity = otpRequestRepository
                .findTopByUser_IdAndChannelAndPurposeAndConsumedAtIsNullAndExpiresAtAfterOrderByCreatedAtDesc(
                        userId, channel, normalizedPurpose, now)
                .orElseThrow(() -> new IllegalArgumentException(
                        "OTP không tồn tại hoặc đã hết hạn. Vui lòng gửi lại OTP mới."));

        int attempts = entity.getAttemptCount() == null ? 0 : entity.getAttemptCount();
        if (attempts >= MAX_ATTEMPTS) {
            entity.setConsumedAt(now);
            otpRequestRepository.save(entity);
            throw new IllegalArgumentException("OTP đã bị khóa do nhập sai quá 5 lần. Vui lòng gửi mã mới.");
        }
        if (!passwordEncoder.matches(code, entity.getOtpHash())) {
            entity.setAttemptCount(attempts + 1);
            if (entity.getAttemptCount() >= MAX_ATTEMPTS) entity.setConsumedAt(now);
            otpRequestRepository.save(entity);
            throw new IllegalArgumentException("OTP không đúng. Còn "
                    + Math.max(0, MAX_ATTEMPTS - entity.getAttemptCount()) + " lần thử.");
        }
        entity.setConsumedAt(now);
        otpRequestRepository.save(entity);
    }

    /** Giữ tương thích cho code cũ; workflow đổi mật khẩu là mặc định. */
    @Transactional
    public void verifyAndConsume(Long userId, String preferredChannel, String otpCode) {
        verifyAndConsume(userId, preferredChannel, PURPOSE_PASSWORD, otpCode);
    }

    public boolean isLargeWithdraw(Long amountChip) {
        return amountChip != null && amountChip >= LARGE_WITHDRAW_THRESHOLD_CHIP;
    }

    private String resolveChannel(UserEntity user, String preferredChannel) {
        String channel = preferredChannel == null ? "" : preferredChannel.trim().toUpperCase();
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
        String p = purpose == null ? "" : purpose.trim().toUpperCase();
        if (PURPOSE_WITHDRAW.equals(p) || PURPOSE_PASSWORD.equals(p)
                || PURPOSE_LINK_BANK.equals(p) || "RESET_PASSWORD".equals(p)) return p;
        return PURPOSE_PASSWORD;
    }

    private String purposeText(String purpose) {
        if (PURPOSE_PASSWORD.equals(purpose) || "RESET_PASSWORD".equals(purpose)) return "Đổi mật khẩu đăng nhập";
        if (PURPOSE_WITHDRAW.equals(purpose)) return "Xác minh yêu cầu rút tiền";
        if (PURPOSE_LINK_BANK.equals(purpose)) return "Liên kết tài khoản ngân hàng";
        return "Xác minh tài khoản";
    }

    private String generateOtp() {
        return String.valueOf(100000 + random.nextInt(900000));
    }

    public record OtpSendResult(String channel, String devCode, LocalDateTime expiresAt, String message) {}
}
