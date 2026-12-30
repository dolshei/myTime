package com.mytime.config;

import com.mytime.auth.AuthRateLimiter;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
class WebConfig implements WebMvcConfigurer {

    private final AuthRateLimiter authRateLimiter;

    WebConfig(AuthRateLimiter authRateLimiter) {
        this.authRateLimiter = authRateLimiter;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(authRateLimiter).addPathPatterns("/api/auth/**", "/api/me/identities/**")
                .excludePathPatterns("/api/auth/logout");
    }
}
