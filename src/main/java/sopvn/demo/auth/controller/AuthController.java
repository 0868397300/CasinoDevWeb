package sopvn.demo.auth.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import sopvn.demo.auth.dto.RegisterForm;
import sopvn.demo.auth.exception.DuplicateUserException;
import sopvn.demo.auth.service.AuthService;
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
        // Chỉ cần @ModelAttribute là Spring sẽ tự tạo form + BindingResult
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
            redirect.addFlashAttribute("registerSuccess", "Đăng ký thành công. Bạn có thể đăng nhập.");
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
    public String loginForm(Model model) {
        model.addAttribute("pageTitle", "Đăng nhập - GamingHub");
        model.addAttribute("vm", homeService.buildHomeVm());
        model.addAttribute("contentTemplate", "client/pages/login");
        model.addAttribute("contentFragment", "content");
        return "client/layout";
    }
}
