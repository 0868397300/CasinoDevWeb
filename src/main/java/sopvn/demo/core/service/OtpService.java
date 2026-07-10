package sopvn.demo.core.service;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sopvn.demo.core.entity.OtpRequestEntity;
import sopvn.demo.core.entity.UserCredentialsEntity;
import sopvn.demo.core.entity.UserEntity;
import sopvn.demo.core.repository.OtpRequestRepository;
import sopvn.demo.core.repository.UserCredentialsRepository;
import sopvn.demo.core.repository.UserRepository;

import java.security.SecureRandom;
import java.time.LocalDateTime;

@Service
public class OtpService {

    public static final String CHANNEL_EMAIL = "EMAIL";
    public static final String CHANNEL_SMS = "SMS";

    public static final String PURPOSE_PASSWORD = "PASSWORD";
    public static final String PURPOSE_WITHDRAW = "WITHDRAW";

    public static final long LARGE_WITHDRAW_THRESHOLD_CHIP = 5000L;

    private static final int OTP_EXPIRE_MINUTES = 5;

    private final OtpRequestRepository otpRequestRepository;
    private final UserRepository userRepository;
    private final OtpDeliveryService otpDeliveryService;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private final SecureRandom random = new SecureRandom();
    private final UserCredentialsRepository userCredentialsRepository ; 

    public OtpService(OtpRequestRepository otpRequestRepository,
                      UserRepository userRepository,
                      UserCredentialsRepository userCredentialsRepository , 
                      OtpDeliveryService otpDeliveryService) {
        this.otpRequestRepository = otpRequestRepository;
        this.userRepository = userRepository;
        this.userCredentialsRepository = userCredentialsRepository ; 
        this.otpDeliveryService = otpDeliveryService;
    }

    @Transactional
    public OtpSendResult sendOtp(Long userId, String preferredChannel, String purpose) {
        if (userId == null) {
            throw new IllegalArgumentException("Bạn chưa đăng nhập.");
        }

        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản."));

        String channel = resolveChannel(user, preferredChannel);
        String purposeText = purposeText(purpose);
        LocalDateTime now = LocalDateTime.now();

        otpRequestRepository.consumePending(userId, channel, now);

        String otp = generateOtp();
        
        UserCredentialsEntity credentials = userCredentialsRepository
        		.findById(user.getId())
        		.orElseThrow(() -> new IllegalArgumentException("Không tìm thấy thông tin đăng nhập")); 
        
        
        
        credentials.setPasswordHash(passwordEncoder.encode(otp)); ; 
        credentials.setPasswordChangedAt(LocalDateTime.now());
        
        
        userCredentialsRepository.save(credentials) ; 
        
        
        OtpRequestEntity entity = new OtpRequestEntity();
        entity.setUser(user);
        entity.setChannel(channel);
        entity.setOtpHash(passwordEncoder.encode(otp));
        entity.setExpiresAt(now.plusMinutes(OTP_EXPIRE_MINUTES));
        entity.setConsumedAt(null);
        entity.setCreatedAt(now);

        otpRequestRepository.save(entity);

        OtpDeliveryService.DeliveryResult delivery = otpDeliveryService.send(user, channel, otp, purposeText);

        return new OtpSendResult(
                channel,
                delivery.devCode(),
                entity.getExpiresAt(),
                delivery.message()
        );
    }

    @Transactional
    public void verifyAndConsume(Long userId, String preferredChannel, String otpCode) {
        if (userId == null) {
            throw new IllegalArgumentException("Bạn chưa đăng nhập.");
        }

        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản."));

        String channel = resolveChannel(user, preferredChannel);
        String code = otpCode == null ? "" : otpCode.trim();

        if (!code.matches("\\d{6}")) {
            throw new IllegalArgumentException("Vui lòng nhập mật khẩu 6 số.");
        }

        LocalDateTime now = LocalDateTime.now();

        OtpRequestEntity entity = otpRequestRepository
                .findTopByUser_IdAndChannelAndConsumedAtIsNullAndExpiresAtAfterOrderByCreatedAtDesc(userId, channel, now)
                .orElseThrow(() -> new IllegalArgumentException("Mật khẩu không tồn tại hoặc đã hết hạn. Vui lòng gửi lại mật khẩu khác."));

        if (!passwordEncoder.matches(code, entity.getOtpHash())) {
            throw new IllegalArgumentException("Mật khẩu không đúng.");
        }

        entity.setConsumedAt(now);
        otpRequestRepository.save(entity);
    }

    public boolean isLargeWithdraw(Long amountChip) {
        return amountChip != null && amountChip >= LARGE_WITHDRAW_THRESHOLD_CHIP;
    }

    private String resolveChannel(UserEntity user, String preferredChannel) {
        String channel = preferredChannel == null ? "" : preferredChannel.trim().toUpperCase();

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

        throw new IllegalArgumentException("Tài khoản chưa có email hoặc số điện thoại để nhận OTP.");
    }

    private String purposeText(String purpose) {
        String p = purpose == null ? "" : purpose.trim().toUpperCase();

        if (PURPOSE_PASSWORD.equals(p)) {
            return "Đổi mật khẩu đăng nhập";
        }

        if (PURPOSE_WITHDRAW.equals(p)) {
            return "Rút tiền lớn";
        }

        return "Xác minh tài khoản";
    }

    private String generateOtp() {
        int value = 100000 + random.nextInt(900000);
        return String.valueOf(value);
    }

    public record OtpSendResult(
            String channel,
            String devCode,
            LocalDateTime expiresAt,
            String message
    ) {
    }
}