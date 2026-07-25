package sopvn.demo.client.service;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sopvn.demo.auth.repository.AccountRepository;
import sopvn.demo.core.entity.UserCredentialsEntity;
import sopvn.demo.core.repository.UserCredentialsRepository;
import sopvn.demo.core.service.OtpService;

import java.time.LocalDateTime;

@Service
public class AccountSecurityService {

    private final UserCredentialsRepository userCredentialsRepository;
    private final AccountRepository accountRepository;
    private final OtpService otpService;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public AccountSecurityService(UserCredentialsRepository userCredentialsRepository,
                                  AccountRepository accountRepository,
                                  OtpService otpService) {
        this.userCredentialsRepository = userCredentialsRepository;
        this.accountRepository = accountRepository;
        this.otpService = otpService;
    }

    @Transactional
    public void changePasswordWithOtp(Long userId,
                                      String currentPassword,
                                      String newPassword,
                                      String confirmPassword,
                                      String otpCode,
                                      String channel,
                                      HttpServletRequest request) {
        if (userId == null) {
            throw new IllegalArgumentException("Bạn chưa đăng nhập.");
        }

        String current = normalize(currentPassword);
        String next = normalize(newPassword);
        String confirm = normalize(confirmPassword);

        if (current == null) {
            throw new IllegalArgumentException("Vui lòng nhập mật khẩu hiện tại.");
        }

        if (next == null || next.length() < 6) {
            throw new IllegalArgumentException("Mật khẩu mới phải có ít nhất 6 ký tự.");
        }

        if (!next.equals(confirm)) {
            throw new IllegalArgumentException("Xác nhận mật khẩu mới không khớp.");
        }

        UserCredentialsEntity credentials = userCredentialsRepository.findById(userId)
                .orElseThrow(() -> new IllegalStateException("Không tìm thấy thông tin đăng nhập."));

        if (!passwordEncoder.matches(current, credentials.getPasswordHash())) {
            throw new IllegalArgumentException("Mật khẩu hiện tại không đúng.");
        }

        otpService.verifyAndConsume(
                userId,
                channel,
                OtpService.PURPOSE_PASSWORD,
                otpCode
        );

        credentials.setPasswordHash(passwordEncoder.encode(next));
        credentials.setPasswordChangedAt(LocalDateTime.now());
        userCredentialsRepository.save(credentials);

        String ip = request != null ? request.getRemoteAddr() : null;
        String ua = request != null ? request.getHeader("User-Agent") : null;
        accountRepository.writeSecurityEvent(userId, "PASSWORD_CHANGE", ip, ua);
    }

    private String normalize(String value) {
        if (value == null) {
            return null;
        }

        String s = value.trim();
        return s.isEmpty() ? null : s;
    }
}