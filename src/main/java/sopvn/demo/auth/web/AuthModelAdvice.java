package sopvn.demo.auth.web;

import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;
import sopvn.demo.auth.repository.AccountRepository;
import sopvn.demo.auth.session.AuthSession;
import sopvn.demo.core.service.WalletService;

@ControllerAdvice
public class AuthModelAdvice {

    private final AccountRepository accountRepository;
    private final WalletService walletService;

    public AuthModelAdvice(AccountRepository accountRepository, WalletService walletService) {
        this.accountRepository = accountRepository;
        this.walletService = walletService;
    }

    @ModelAttribute("authUserId")
    public Long authUserId(HttpSession session) {
        return AuthSession.getUserId(session);
    }

    @ModelAttribute("authUsername")
    public String authUsername(HttpSession session) {
        Long uid = AuthSession.getUserId(session);
        if (uid == null) return null;
        return accountRepository.getUsername(uid);
    }

    @ModelAttribute("authChipBalance")
    public Long authChipBalance(HttpSession session) {
        Long uid = AuthSession.getUserId(session);
        if (uid == null) return null;
        long wid = walletService.ensureWallet(uid);
        return walletService.getAvailableBalance(wid);
    }
}
