package sopvn.demo.auth.service;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import sopvn.demo.auth.dto.RegisterForm;
import sopvn.demo.auth.exception.DuplicateUserException;
import sopvn.demo.auth.repository.AccountRepository;

@Service
public class AuthService {

    private final AccountRepository accountRepository;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public AuthService(AccountRepository accountRepository) {
        this.accountRepository = accountRepository;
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

        String ip = request != null ? request.getRemoteAddr() : null;
        String ua = request != null ? request.getHeader("User-Agent") : null;
        accountRepository.writeSecurityEvent(userId, "REGISTER", ip, ua);

        return userId;
    }
}
