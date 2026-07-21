package sopvn.demo.auth.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebMvcAuthConfig implements WebMvcConfigurer {

    private final AuthRequiredInterceptor authRequiredInterceptor;
    private final AdminRequiredInterceptor adminRequiredInterceptor;

    public WebMvcAuthConfig(AuthRequiredInterceptor authRequiredInterceptor,
                            AdminRequiredInterceptor adminRequiredInterceptor) {
        this.authRequiredInterceptor = authRequiredInterceptor;
        this.adminRequiredInterceptor = adminRequiredInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(authRequiredInterceptor)
                .addPathPatterns(
                        "/games/**",
                        "/api/games/**",
                        "/api/slots/**",
                        "/gamedt/**",
                        "/api/gamedt/**"
                )
                .excludePathPatterns(
                        "/auth/**",
                        "/",
                        "/error",
                        "/css/**",
                        "/js/**",
                        "/images/**",
                        "/webjars/**",
                        "/client/**",
                        "/admin/**",
                        "/assets/**",
                        "/favicon.ico",
                        "/games/*/detail"
                );

        registry.addInterceptor(adminRequiredInterceptor)
                .addPathPatterns(
                        "/admin/**",
                        "/api/admin/**"
                )
                .excludePathPatterns(
                        "/auth/**",
                        "/error",
                        "/css/**",
                        "/js/**",
                        "/images/**",
                        "/webjars/**",
                        "/client/**",
                        "/assets/**",
                        "/admin/js/**",
                        "/admin/css/**",
                        "/admin/vendors/**",
                        "/admin/images/**",
                        "/admin/fonts/**",
                        "/admin/scss/**",
                        "/favicon.ico"
                );
    }
}