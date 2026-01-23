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
import sopvn.demo.auth.dto.RegisterForm;
import sopvn.demo.auth.exception.DuplicateUserException;
import sopvn.demo.auth.service.AuthService;
import sopvn.demo.auth.session.AuthSession;
import sopvn.demo.core.service.HomeService;

@Controller
public class AuthController {

    private final AuthService authService;
    private final HomeService homeService;

    public AuthController(AuthService authService, HomeService homeService) {
        this.authService = authService;
        this.homeService = homeService;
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
            long userId = authService.login(form.getLoginKey(), form.getPassword());
            AuthSession.setUserId(session, userId);
            authService.markLoginSuccess(userId, request);

            if (next != null && !next.isBlank()) {
                return "redirect:" + next;
            }
            redirect.addFlashAttribute("loginSuccess", "Đăng nhập thành công");
            return "redirect:/";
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

    @PostMapping("/auth/logout")
    public String logout(HttpSession session) {
        AuthSession.clear(session);
        return "redirect:/";
    }
}
