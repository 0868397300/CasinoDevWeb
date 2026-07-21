package sopvn.demo.auth.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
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
import sopvn.demo.auth.rbac.AdminAccessPolicy;
import sopvn.demo.auth.session.AuthSession;
import sopvn.demo.core.service.HomeService;
import sopvn.demo.game.service.GameRoomPresenceService;

@Controller
public class AuthController {

    private final AuthService authService;
    private final HomeService homeService;
    private final GameRoomPresenceService gameRoomPresenceService;

    public AuthController(AuthService authService,
                          HomeService homeService,
                          GameRoomPresenceService gameRoomPresenceService) {
        this.authService = authService;
        this.homeService = homeService;
        this.gameRoomPresenceService = gameRoomPresenceService;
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

        try {
            LoginResult loginResult = authService.login(form.getLoginKey(), form.getPassword());
            long userId = loginResult.userId();
            String roleCode = loginResult.roleCode();

            AuthSession.setUserId(session, userId);
            AuthSession.setRoleCode(session, roleCode);
            authService.markLoginSuccess(userId, request);

            String target = resolveRedirectTarget(next, roleCode);
            redirect.addFlashAttribute("loginSuccess", "Đăng nhập thành công");
            return "redirect:" + target;
        } catch (Exception ex) {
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

        return adminRole ? "/admin/dashboard" : "/";
    }

    @PostMapping("/auth/logout")
    public String logout(HttpSession session) {
        Long userId = AuthSession.getUserId(session);
        gameRoomPresenceService.leaveAllRooms(userId);
        AuthSession.clear(session);
        return "redirect:/";
    }
}
