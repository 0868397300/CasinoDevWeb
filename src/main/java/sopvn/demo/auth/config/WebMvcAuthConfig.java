package sopvn.demo.auth.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebMvcAuthConfig implements WebMvcConfigurer {

    private final AuthRequiredInterceptor authRequiredInterceptor;

    public WebMvcAuthConfig(AuthRequiredInterceptor authRequiredInterceptor) {
        this.authRequiredInterceptor = authRequiredInterceptor;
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
                        "/favicon.ico"
                );
    }
}