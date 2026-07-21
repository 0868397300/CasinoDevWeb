package sopvn.demo.auth.web;

import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;
import sopvn.demo.auth.repository.AccountRepository;
import sopvn.demo.auth.config.AdminRequiredInterceptor;
import sopvn.demo.auth.session.AuthSession;
import sopvn.demo.auth.rbac.AdminAccessPolicy;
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


    @ModelAttribute("authRoleName")
    public String authRoleName(HttpSession session) {
        return AdminAccessPolicy.displayName(AuthSession.getRoleCode(session));
    }

    @ModelAttribute("authCanCore")
    public boolean authCanCore(HttpSession session) {
        return AdminAccessPolicy.canAccessModule(AuthSession.getRoleCode(session), AdminAccessPolicy.CORE_ADMIN);
    }

    @ModelAttribute("authCanAudit")
    public boolean authCanAudit(HttpSession session) {
        return AdminAccessPolicy.canAccessModule(AuthSession.getRoleCode(session), AdminAccessPolicy.ADMIN_AUDITOR);
    }

    @ModelAttribute("authCanGame")
    public boolean authCanGame(HttpSession session) {
        return AdminAccessPolicy.canAccessModule(AuthSession.getRoleCode(session), AdminAccessPolicy.GAME_MANAGER);
    }

    @ModelAttribute("authCanPayment")
    public boolean authCanPayment(HttpSession session) {
        return AdminAccessPolicy.canAccessModule(AuthSession.getRoleCode(session), AdminAccessPolicy.PAYMENT_ADMIN);
    }

    @ModelAttribute("authCanPromo")
    public boolean authCanPromo(HttpSession session) {
        return AdminAccessPolicy.canAccessModule(AuthSession.getRoleCode(session), AdminAccessPolicy.PROMO_MANAGER);
    }

    @ModelAttribute("authCanRisk")
    public boolean authCanRisk(HttpSession session) {
        return AdminAccessPolicy.canAccessModule(AuthSession.getRoleCode(session), AdminAccessPolicy.RISK_ANALYST);
    }

    @ModelAttribute("authCanSupport")
    public boolean authCanSupport(HttpSession session) {
        return AdminAccessPolicy.canAccessModule(AuthSession.getRoleCode(session), AdminAccessPolicy.SUPPORT_AGENT);
    }

    @ModelAttribute("authCanWallet")
    public boolean authCanWallet(HttpSession session) {
        return AdminAccessPolicy.canAccessModule(AuthSession.getRoleCode(session), AdminAccessPolicy.WALLET_ADMIN);
    }

    @ModelAttribute("adminAccessDeniedMessage")
    public String adminAccessDeniedMessage(HttpSession session) {
        Object message = session.getAttribute(AdminRequiredInterceptor.ACCESS_DENIED_FLASH);
        if (message == null) {
            return null;
        }
        session.removeAttribute(AdminRequiredInterceptor.ACCESS_DENIED_FLASH);
        return String.valueOf(message);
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
