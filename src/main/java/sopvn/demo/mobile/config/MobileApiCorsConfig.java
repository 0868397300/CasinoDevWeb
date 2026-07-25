package sopvn.demo.mobile.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * CORS for the Flutter web development server. Flutter web runs on a random
 * localhost port, while Spring Boot serves APIs and image assets on :8080.
 * Native Android is not restricted by browser CORS but shares the same URLs.
 */
@Configuration
public class MobileApiCorsConfig implements WebMvcConfigurer {

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/mobile/**")
                .allowedOriginPatterns("http://localhost:*", "http://127.0.0.1:*")
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .exposedHeaders("Content-Type", "Content-Length", "Cache-Control", "ETag", "Last-Modified")
                .allowCredentials(false)
                .maxAge(3600);

        // NetworkImage/CanvasKit fetches these files through XHR when Flutter
        // runs on Chrome. Without CORS the API succeeds but banners, promos and
        // game thumbnails are rejected by the browser.
        registry.addMapping("/client/**")
                .allowedOriginPatterns("http://localhost:*", "http://127.0.0.1:*")
                .allowedMethods("GET", "HEAD", "OPTIONS")
                .allowedHeaders("*")
                .exposedHeaders("Content-Type", "Content-Length", "Cache-Control", "ETag", "Last-Modified")
                .allowCredentials(false)
                .maxAge(86400);

        registry.addMapping("/uploads/**")
                .allowedOriginPatterns("http://localhost:*", "http://127.0.0.1:*")
                .allowedMethods("GET", "HEAD", "OPTIONS")
                .allowedHeaders("*")
                .exposedHeaders("Content-Type", "Content-Length", "Cache-Control", "ETag", "Last-Modified")
                .allowCredentials(false)
                .maxAge(86400);
    }
}
