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
import sopvn.demo.core.web.ClientIpResolver;

@Service
public class AuthService {

    private final AccountRepository accountRepository;
    private final UserDeviceService userDeviceService;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public AuthService(AccountRepository accountRepository,
                       UserDeviceService userDeviceService) {
        this.accountRepository = accountRepository;
        this.userDeviceService = userDeviceService;
    }

    @Transactional
    public long register(RegisterForm form, HttpServletRequest request) {
        String username = form.getUsername() == null ? null : form.getUsername().trim();
        String email = form.getEmail() == null ? null : form.getEmail().trim();
        String phone = form.getPhone() == null ? null : form.getPhone().trim();

        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("Invalid username");
        }

        if (accountRepository.existsUsername(username)) {
            throw new DuplicateUserException("username", "Username already exists");
        }

        if (email != null && !email.isBlank() && accountRepository.existsEmail(email)) {
            throw new DuplicateUserException("email", "Email already exists");
        }

        if (phone != null && !phone.isBlank() && accountRepository.existsPhone(phone)) {
            throw new DuplicateUserException("phone", "Phone number already exists");
        }

        long userId = accountRepository.insertUser(username, email, phone);

        String hash = passwordEncoder.encode(form.getPassword());
        accountRepository.insertCredentials(userId, hash);

        long roleId = accountRepository.ensureRolePlayerAndGetId();
        accountRepository.assignRole(userId, roleId);

        // New accounts are only created with a CHIP wallet with an initial balance of 0.
        // Registration bonuses and WELCOME_BONUS ledger entries are no longer added.
        accountRepository.createDefaultWallet(userId);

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
            throw new IllegalArgumentException("Incorrect username or password");
        }

        String hash = accountRepository.getPasswordHash(userId);

        if (hash == null || !passwordEncoder.matches(rawPassword, hash)) {
            throw new IllegalArgumentException("Incorrect username or password");
        }

        String roleCode = AdminAccessPolicy.normalizeRole(accountRepository.findPrimaryRoleCode(userId));

        if (roleCode == null || roleCode.isBlank()) {
            roleCode = AdminAccessPolicy.PLAYER;
        }
        if (!AdminAccessPolicy.isKnownRole(roleCode)) {
            throw new IllegalArgumentException("This account role is not supported by the system.");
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