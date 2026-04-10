package sopvn.demo.auth.config;

import java.nio.file.Paths;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    private final AuthRequiredInterceptor authRequiredInterceptor;

    public WebMvcConfig(AuthRequiredInterceptor authRequiredInterceptor) {
        this.authRequiredInterceptor = authRequiredInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(authRequiredInterceptor)
                .addPathPatterns(
                        "/games/**",
                        "/api/game/**",
                        "/api/slots/**",
                        "/wallet/**",
                        "/gamedt/**",
                        "/api/gamedt/**"
                );
    }
    
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // Tính đường dẫn tuyệt đối của thư mục uploads/ từ working directory
        String uploadsAbsPath = Paths.get(System.getProperty("user.dir"), "uploads")
                .toUri().toString();   // file:///C:/path/to/project/uploads/
 
        // Map URL /uploads/** → thư mục uploads/ trên disk
        // Ảnh promo sẽ có URL: /uploads/admin/images/promo/<uuid>.jpg
        registry.addResourceHandler("/uploads/**")
                .addResourceLocations(uploadsAbsPath);
    }
}