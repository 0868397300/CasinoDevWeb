package sopvn.demo.auth.service;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sopvn.demo.auth.dto.LoginResult;
import sopvn.demo.auth.dto.RegisterForm;
import sopvn.demo.auth.exception.DuplicateUserException;
import sopvn.demo.auth.repository.AccountRepository;
import sopvn.demo.auth.rbac.AdminAccessPolicy;
import sopvn.demo.client.service.UserDeviceService;
import sopvn.demo.core.service.WalletService;
import sopvn.demo.core.web.ClientIpResolver;

@Service
public class AuthService {

    public static final long NEW_USER_BONUS_CHIPS = 10_000L;

    private final AccountRepository accountRepository;
    private final WalletService walletService;
    private final UserDeviceService userDeviceService;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public AuthService(AccountRepository accountRepository,
                       WalletService walletService,
                       UserDeviceService userDeviceService) {
        this.accountRepository = accountRepository;
        this.walletService = walletService;
        this.userDeviceService = userDeviceService;
    }

    @Transactional
    public long register(RegisterForm form, HttpServletRequest request) {
        String username = form.getUsername() == null ? null : form.getUsername().trim();
        String email = form.getEmail() == null ? null : form.getEmail().trim();
        String phone = form.getPhone() == null ? null : form.getPhone().trim();

        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("Username không hợp lệ");
        }

        if (accountRepository.existsUsername(username)) {
            throw new DuplicateUserException("username", "Username đã tồn tại");
        }

        if (email != null && !email.isBlank() && accountRepository.existsEmail(email)) {
            throw new DuplicateUserException("email", "Email đã tồn tại");
        }

        if (phone != null && !phone.isBlank() && accountRepository.existsPhone(phone)) {
            throw new DuplicateUserException("phone", "Số điện thoại đã tồn tại");
        }

        long userId = accountRepository.insertUser(username, email, phone);

        String hash = passwordEncoder.encode(form.getPassword());
        accountRepository.insertCredentials(userId, hash);

        long roleId = accountRepository.ensureRolePlayerAndGetId();
        accountRepository.assignRole(userId, roleId);

        accountRepository.createDefaultWallet(userId);
        long walletId = walletService.ensureWallet(userId);

        walletService.credit(
                walletId,
                "BONUS",
                NEW_USER_BONUS_CHIPS,
                "AUTH",
                userId,
                "WELCOME_BONUS_" + userId
        );

        String ip = ClientIpResolver.resolve(request);
        String ua = request != null ? request.getHeader("User-Agent") : null;

        accountRepository.writeSecurityEvent(userId, "REGISTER", ip, ua);
        userDeviceService.touchDevice(userId, request);

        return userId;
    }

    @Transactional(readOnly = true)
    public LoginResult login(String loginKey, String rawPassword) {
        Long userId = accountRepository.findUserIdByLoginKey(loginKey);

        if (userId == null) {
            throw new IllegalArgumentException("Sai tài khoản hoặc mật khẩu");
        }

        String hash = accountRepository.getPasswordHash(userId);

        if (hash == null || !passwordEncoder.matches(rawPassword, hash)) {
            throw new IllegalArgumentException("Sai tài khoản hoặc mật khẩu");
        }

        String roleCode = AdminAccessPolicy.normalizeRole(accountRepository.findPrimaryRoleCode(userId));

        if (roleCode == null || roleCode.isBlank()) {
            roleCode = AdminAccessPolicy.PLAYER;
        }
        if (!AdminAccessPolicy.isKnownRole(roleCode)) {
            throw new IllegalArgumentException("Vai trò tài khoản chưa được hệ thống hỗ trợ.");
        }

        return new LoginResult(userId, roleCode);
    }

    @Transactional
    public void markLoginSuccess(long userId, HttpServletRequest request) {
        accountRepository.updateLastLogin(userId);

        String ip = ClientIpResolver.resolve(request);
        String ua = request != null ? request.getHeader("User-Agent") : null;

        accountRepository.writeSecurityEvent(userId, "LOGIN", ip, ua);
        userDeviceService.touchDevice(userId, request);
    }
}