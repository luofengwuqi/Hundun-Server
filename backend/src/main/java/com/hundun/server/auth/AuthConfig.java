package com.hundun.server.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hundun.server.user.IdentityMapper;
import com.hundun.server.user.UserMapper;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * 鉴权装配：口令哈希与会话 Filter。
 * 只用 spring-security-crypto 的 BCrypt，不启用 Spring Security 的过滤链。
 */
@Configuration
public class AuthConfig {

    /** BCrypt，强度 12（README 技术默认）。 */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    public FilterRegistrationBean<AuthFilter> authFilterRegistration(SessionService sessionService,
                                                                     UserMapper userMapper,
                                                                     IdentityMapper identityMapper,
                                                                     ObjectMapper objectMapper) {
        AuthFilter filter = new AuthFilter(sessionService, userMapper, identityMapper, objectMapper);
        FilterRegistrationBean<AuthFilter> registration = new FilterRegistrationBean<>(filter);
        registration.addUrlPatterns("/api/*");
        registration.setName("authFilter");
        registration.setOrder(1);
        return registration;
    }
}
