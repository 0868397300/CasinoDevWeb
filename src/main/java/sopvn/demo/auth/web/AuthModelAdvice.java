package sopvn.demo.auth.web;

import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;
import sopvn.demo.auth.repository.AccountRepository;
import sopvn.demo.auth.session.AuthSession;
import sopvn.demo.core.service.WalletService;
import sopvn.demo.promo.repository.*;

@ControllerAdvice
public class AuthModelAdvice {

    private final AccountRepository accountRepository;
    private final WalletService walletService;
    private final VipRepository vipRepository;
    
    public AuthModelAdvice(AccountRepository accountRepository, WalletService walletService, VipRepository vipRepository) {
        this.accountRepository = accountRepository;
        this.walletService = walletService;
        this.vipRepository = vipRepository;
    }


    @ModelAttribute("authUserId")
    public Long authUserId(HttpSession session) {
        return AuthSession.getUserId(session);
    }


    @ModelAttribute("authRoleCode")
    public String authRoleCode(HttpSession session) {
        return AuthSession.getRoleCode(session);
    }

    @ModelAttribute("authIsAdmin")
    public boolean authIsAdmin(HttpSession session) {
        return AuthSession.isAdminRole(AuthSession.getRoleCode(session));
    }

    @ModelAttribute("authUsername")
    public String authUsername(HttpSession session) {
        Long uid = AuthSession.getUserId(session);
        if (uid == null) return null;
        return accountRepository.getUsername(uid);
    }

    /**
     * Giữ lại tên cũ để các màn game đang dùng không bị vỡ.
     * authChipBalance = tiền khả dụng, chỉ số này mới dùng để cược/rút.
     */
    @ModelAttribute("authChipBalance")
    public Long authChipBalance(HttpSession session) {
        Long uid = AuthSession.getUserId(session);
        if (uid == null) return null;
        long wid = walletService.ensureWallet(uid);
        return walletService.getBalanceBreakdown(wid).availableBalance();
    }

    @ModelAttribute("authAvailableBalance")
    public Long authAvailableBalance(HttpSession session) {
        Long uid = AuthSession.getUserId(session);
        if (uid == null) return null;
        long wid = walletService.ensureWallet(uid);
        return walletService.getBalanceBreakdown(wid).availableBalance();
    }

    @ModelAttribute("authHeldBalance")
    public Long authHeldBalance(HttpSession session) {
        Long uid = AuthSession.getUserId(session);
        if (uid == null) return null;
        long wid = walletService.ensureWallet(uid);
        return walletService.getBalanceBreakdown(wid).heldBalance();
    }

    @ModelAttribute("authTotalBalance")
    public Long authTotalBalance(HttpSession session) {
        Long uid = AuthSession.getUserId(session);
        if (uid == null) return null;
        long wid = walletService.ensureWallet(uid);
        return walletService.getBalanceBreakdown(wid).totalBalance();
    }
    
    @ModelAttribute("authVipName")
    public String authVipName(HttpSession session) {
        Long uid = AuthSession.getUserId(session);
        if (uid == null) return null;
        return vipRepository.getVipTierName(uid);
    }
}
