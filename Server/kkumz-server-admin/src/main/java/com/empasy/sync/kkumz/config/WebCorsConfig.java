package com.empasy.sync.kkumz.config;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.Arrays;

/**
 * Kkumz 웹 MVC 보안(CORS 신뢰 오리진 제한 + JWT 인증/인가 인터셉터) 설정
 */
@Configuration
@RequiredArgsConstructor
public class WebCorsConfig implements WebMvcConfigurer {

    private static final String DEFAULT_ALLOWED_ORIGINS =
            "http://localhost:*,http://127.0.0.1:*,https://*.empasy.io,https://*.today-safe.com,https://*.kkumz.kr";

    private final KkumzAuthInterceptor authInterceptor;

    @Value("${sync.cors.allowed-origins:" + DEFAULT_ALLOWED_ORIGINS + "}")
    private String allowedOrigins;

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        String source = (allowedOrigins != null && !allowedOrigins.isBlank()) ? allowedOrigins : DEFAULT_ALLOWED_ORIGINS;
        String[] patterns = Arrays.stream(source.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty() && !"*".equals(s))
                .toArray(String[]::new);
        if (patterns.length == 0) {
            patterns = DEFAULT_ALLOWED_ORIGINS.split(",");
        }
        registry.addMapping("/api/v1/kkumz/**")
                .allowedOriginPatterns(patterns)
                .allowedMethods("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS")
                .allowedHeaders("Authorization", "Content-Type", "X-Access-Token", "X-Requested-With", "Accept-Language", "Idempotency-Key")
                .allowCredentials(true)
                .maxAge(3600);
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(authInterceptor)
                .addPathPatterns("/api/v1/kkumz/**");
    }
}
