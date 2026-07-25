package sopvn.demo.auth.controller;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import sopvn.demo.auth.dto.LoginForm;
import sopvn.demo.auth.dto.LoginResult;
import sopvn.demo.auth.dto.RegisterForm;
import sopvn.demo.auth.exception.DuplicateUserException;
import sopvn.demo.auth.service.AuthService;
import sopvn.demo.auth.service.SingleLoginSessionService;
import sopvn.demo.auth.rbac.AdminAccessPolicy;
import sopvn.demo.auth.session.AuthSession;
import sopvn.demo.core.service.HomeService;
import sopvn.demo.game.service.GameRoomPresenceService;

import java.util.UUID;

@Controller
public class AuthController {

    private final AuthService authService;
    private final HomeService homeService;
    private final GameRoomPresenceService gameRoomPresenceService;
    private final SingleLoginSessionService singleLoginSessionService;

    public AuthController(AuthService authService,
                          HomeService homeService,
                          GameRoomPresenceService gameRoomPresenceService,
                          SingleLoginSessionService singleLoginSessionService) {
        this.authService = authService;
        this.homeService = homeService;
        this.gameRoomPresenceService = gameRoomPresenceService;
        this.singleLoginSessionService = singleLoginSessionService;
    }

    @GetMapping("/auth/register")
    public String registerForm(@ModelAttribute("form") RegisterForm form, Model model) {
        model.addAttribute("pageTitle", "Đăng ký - GamingHub");
        model.addAttribute("vm", homeService.buildHomeVm());
        model.addAttribute("contentTemplate", "client/pages/register");
        model.addAttribute("contentFragment", "content");
        return "client/layout";
    }

    @PostMapping("/auth/register")
    public String registerSubmit(
            @Valid @ModelAttribute("form") RegisterForm form,
            BindingResult binding,
            HttpServletRequest request,
            RedirectAttributes redirect,
            Model model
    ) {
        if (binding.hasErrors()) {
            model.addAttribute("pageTitle", "Đăng ký - GamingHub");
            model.addAttribute("vm", homeService.buildHomeVm());
            model.addAttribute("contentTemplate", "client/pages/register");
            model.addAttribute("contentFragment", "content");
            return "client/layout";
        }

        try {
            authService.register(form, request);
            redirect.addFlashAttribute("registerSuccess", "Đăng ký thành công. Bạn được tặng 10,000 chip và có thể đăng nhập ngay.");
            return "redirect:/auth/login";
        } catch (DuplicateUserException ex) {
            binding.rejectValue(ex.getField(), "duplicate", ex.getMessage());
        } catch (Exception ex) {
            binding.reject("register_failed", "Không thể đăng ký lúc này. Vui lòng thử lại.");
        }

        model.addAttribute("pageTitle", "Đăng ký - GamingHub");
        model.addAttribute("vm", homeService.buildHomeVm());
        model.addAttribute("contentTemplate", "client/pages/register");
        model.addAttribute("contentFragment", "content");
        return "client/layout";
    }

    @GetMapping("/auth/login")
    public String loginForm(
            @ModelAttribute("form") LoginForm form,
            @RequestParam(value = "next", required = false) String next,
            Model model
    ) {
        model.addAttribute("pageTitle", "Đăng nhập - GamingHub");
        model.addAttribute("vm", homeService.buildHomeVm());
        model.addAttribute("next", next);
        model.addAttribute("contentTemplate", "client/pages/login");
        model.addAttribute("contentFragment", "content");
        return "client/layout";
    }

    @PostMapping("/auth/login")
    public String loginSubmit(
            @Valid @ModelAttribute("form") LoginForm form,
            BindingResult binding,
            @RequestParam(value = "next", required = false) String next,
            HttpServletRequest request,
            HttpServletResponse response,
            HttpSession session,
            RedirectAttributes redirect,
            Model model
    ) {
        if (binding.hasErrors()) {
            model.addAttribute("pageTitle", "Đăng nhập - GamingHub");
            model.addAttribute("vm", homeService.buildHomeVm());
            model.addAttribute("next", next);
            model.addAttribute("contentTemplate", "client/pages/login");
            model.addAttribute("contentFragment", "content");
            return "client/layout";
        }

        Long claimedUserId = null;
        Long previousUserId = AuthSession.getUserId(session);
        try {
            LoginResult loginResult = authService.login(form.getLoginKey(), form.getPassword());
            long userId = loginResult.userId();
            String roleCode = loginResult.roleCode();

            // Khóa phiên trước khi ghi vào HttpSession để hai request đăng nhập đồng thời
            // không thể cùng vượt qua. Website và mobile dùng chung bảng phiên hoạt động.
            UUID webDeviceId = resolveWebDeviceId(request, response);
            session.setAttribute("WEB_DEVICE_ID", webDeviceId);

            // Nếu người dùng đang đổi tài khoản ngay trong cùng một JSESSIONID,
            // phải nhả khóa của tài khoản cũ trước. Bảng active_login_sessions có
            // unique(session_key), nên claim tài khoản mới trước sẽ tự gây lỗi.
            if (previousUserId != null && !previousUserId.equals(userId)) {
                singleLoginSessionService.releaseWeb(previousUserId, session.getId());
                AuthSession.clear(session);
            }

            singleLoginSessionService.claimWeb(userId, session.getId(), webDeviceId);
            claimedUserId = userId;

            authService.markLoginSuccess(userId, request);
            AuthSession.setUserId(session, userId);
            AuthSession.setRoleCode(session, roleCode);

            String target = resolveRedirectTarget(next, roleCode);
            redirect.addFlashAttribute("loginSuccess", "Đăng nhập thành công");
            return "redirect:" + target;
        } catch (Exception ex) {
            Long currentSessionUserId = AuthSession.getUserId(session);
            if (claimedUserId != null && !claimedUserId.equals(currentSessionUserId)) {
                singleLoginSessionService.releaseWeb(claimedUserId, session.getId());
            }
            binding.reject("login_failed", ex.getMessage() == null ? "Sai tài khoản hoặc mật khẩu" : ex.getMessage());
        }

        model.addAttribute("pageTitle", "Đăng nhập - GamingHub");
        model.addAttribute("vm", homeService.buildHomeVm());
        model.addAttribute("next", next);
        model.addAttribute("contentTemplate", "client/pages/login");
        model.addAttribute("contentFragment", "content");
        return "client/layout";
    }

    private String resolveRedirectTarget(String next, String roleCode) {
        String normalizedRole = AdminAccessPolicy.normalizeRole(roleCode);
        boolean adminRole = AuthSession.isAdminRole(normalizedRole);

        if (next != null && !next.isBlank() && next.startsWith("/") && !next.startsWith("//")) {
            boolean adminTarget = next.startsWith("/admin") || next.startsWith("/api/admin");
            if (adminTarget && adminRole && AdminAccessPolicy.canAccessPath(normalizedRole, next)) {
                return next;
            }
            if (!adminTarget && AuthSession.isClientRole(normalizedRole)) {
                return next;
            }
        }

        return adminRole ? AdminAccessPolicy.defaultLandingPath(normalizedRole) : "/";
    }

    private static final String EPHEMERAL_WEB_EPOCH_ATTR = "EPHEMERAL_WEB_EPOCH";
    private static final String EXTERNAL_PAYMENT_UNTIL_ATTR = "EXTERNAL_PAYMENT_UNTIL";

    @PostMapping("/auth/session/resume")
    public ResponseEntity<Void> resumeBrowserSession(@RequestParam long epoch,
                                                     HttpSession session) {
        Long userId = AuthSession.getUserId(session);
        if (userId == null) {
            return ResponseEntity.status(401).build();
        }
        synchronized (session) {
            long currentEpoch = session.getAttribute(EPHEMERAL_WEB_EPOCH_ATTR) instanceof Number n
                    ? n.longValue()
                    : Long.MIN_VALUE;
            if (epoch >= currentEpoch) {
                session.setAttribute(EPHEMERAL_WEB_EPOCH_ATTR, epoch);
                singleLoginSessionService.touchWeb(userId, session.getId());
                session.setAttribute("SINGLE_LOGIN_TOUCH_LAST", System.currentTimeMillis());
            }
        }
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/auth/session/external-payment")
    public ResponseEntity<Void> prepareExternalPayment(HttpSession session) {
        Long userId = AuthSession.getUserId(session);
        if (userId == null) {
            return ResponseEntity.status(401).build();
        }
        long until = System.currentTimeMillis() + 20 * 60 * 1000L;
        session.setAttribute(EXTERNAL_PAYMENT_UNTIL_ATTR, until);
        singleLoginSessionService.extendWebForExternalPayment(userId, session.getId(), 20 * 60);
        session.setAttribute("SINGLE_LOGIN_TOUCH_LAST", System.currentTimeMillis());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/auth/session/closing")
    public ResponseEntity<Void> markBrowserClosing(@RequestParam long epoch,
                                                   HttpSession session) {
        Long userId = AuthSession.getUserId(session);
        Object externalUntilValue = session.getAttribute(EXTERNAL_PAYMENT_UNTIL_ATTR);
        long externalUntil = externalUntilValue instanceof Number n ? n.longValue() : 0L;
        if (externalUntil > System.currentTimeMillis()) {
            return ResponseEntity.noContent().build();
        }
        session.removeAttribute(EXTERNAL_PAYMENT_UNTIL_ATTR);
        if (userId != null) {
            synchronized (session) {
                long currentEpoch = session.getAttribute(EPHEMERAL_WEB_EPOCH_ATTR) instanceof Number n
                        ? n.longValue()
                        : Long.MIN_VALUE;
                // Ignore a delayed pagehide from the previous page after the new page
                // has already resumed with a newer epoch.
                if (epoch >= currentEpoch) {
                    session.setAttribute(EPHEMERAL_WEB_EPOCH_ATTR, epoch);
                    singleLoginSessionService.markWebClosing(userId, session.getId());
                    session.removeAttribute("SINGLE_LOGIN_TOUCH_LAST");
                }
            }
        }
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/auth/logout")
    public String logout(HttpSession session) {
        Long userId = AuthSession.getUserId(session);
        String sessionId = session.getId();
        try {
            gameRoomPresenceService.leaveAllRooms(userId);
        } catch (Exception ignored) {
            // Dọn trạng thái game là dữ liệu phụ, không được làm kẹt phiên đăng nhập.
        } finally {
            singleLoginSessionService.releaseWeb(userId, sessionId);
            // Fallback cho trường hợp JSESSIONID đã đổi trước khi người dùng bấm Logout.
            singleLoginSessionService.releaseWebForUser(userId);
            AuthSession.clear(session);
            try {
                session.invalidate();
            } catch (IllegalStateException ignored) {
            }
        }
        return "redirect:/auth/login?logout=1";
    }
    private static final String WEB_DEVICE_COOKIE = "CASINO_WEB_DEVICE";

    private UUID resolveWebDeviceId(HttpServletRequest request, HttpServletResponse response) {
        if (request.getCookies() != null) {
            for (Cookie cookie : request.getCookies()) {
                if (WEB_DEVICE_COOKIE.equals(cookie.getName())) {
                    try {
                        return UUID.fromString(cookie.getValue());
                    } catch (IllegalArgumentException ignored) {
                        break;
                    }
                }
            }
        }

        UUID deviceId = UUID.randomUUID();
        Cookie cookie = new Cookie(WEB_DEVICE_COOKIE, deviceId.toString());
        cookie.setPath("/");
        cookie.setHttpOnly(true);
        cookie.setSecure(request.isSecure());
        cookie.setMaxAge(365 * 24 * 60 * 60);
        cookie.setAttribute("SameSite", "Lax");
        response.addCookie(cookie);
        return deviceId;
    }

}
