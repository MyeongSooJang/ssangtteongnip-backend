package com.ssangtteongnip.global.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class CorsConfig implements WebMvcConfigurer {
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOriginPatterns(
                        "http://localhost:5173",
                        "https://*.vercel.app",
                        "https://job-tracker-frontend-beryl-two.vercel.app",
                        "https://ssangtteongnip.com",
                        "https://www.ssangtteongnip.com",
                        // 지원 감지 브라우저 확장. ID는 확장 manifest의 key로 고정된다.
                        "chrome-extension://jbgcaoefjogadpgicbhlcccabnllfcjm")
                .allowedMethods("GET", "POST", "PATCH", "PUT", "DELETE")
                .allowedHeaders("*")
                .exposedHeaders("Content-Disposition");
    }
}
