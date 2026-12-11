package com.fraudshield.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class CorsConfig implements WebMvcConfigurer {
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/" + "**")
            .allowedOrigins(
                "http" + "://localhost:5173",
                "http" + "://127.0.0.1:5173",
                "https" + "://fraud-shield-ai-deploy.vercel.app",
                "https" + "://fraud-shield-ai-deploy-bzdpne9gc-lakshyav.vercel.app"
            )
            .allowedMethods("GET", "POST", "OPTIONS")
            .allowedHeaders("*");
    }
}
