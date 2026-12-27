package com.opsmanager.auth.infrastructure.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.opsmanager.auth.application.port.out.MembershipDirectoryPort;
import com.opsmanager.auth.application.port.out.UserAccountPort;
import com.opsmanager.auth.infrastructure.security.JwtAuthenticationFilter;
import com.opsmanager.auth.infrastructure.security.JwtTokenService;
import com.opsmanager.shared.presentation.security.CorsProperties;
import com.opsmanager.shared.presentation.security.RestAccessDeniedHandler;
import com.opsmanager.shared.presentation.security.RestAuthenticationEntryPoint;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * Configuração de segurança HTTP (M1). API stateless: saúde, documentação, registro, login, refresh
 * e aceite de convite são públicos; as demais rotas exigem JWT válido, com RBAC aplicado por
 * {@code @PreAuthorize} nos controllers.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private static final String[] PUBLIC_ENDPOINTS = {
        "/actuator/health",
        "/actuator/health/**",
        "/actuator/info",
        "/v3/api-docs",
        "/v3/api-docs/**",
        "/swagger-ui/**",
        "/swagger-ui.html"
    };

    private static final String[] PUBLIC_POST_ENDPOINTS = {
        "/api/v1/auth/register",
        "/api/v1/auth/login",
        "/api/v1/auth/refresh",
        "/api/v1/invitations/*/accept"
    };

    private final ObjectMapper objectMapper;
    private final CorsProperties corsProperties;
    private final JwtTokenService jwtTokenService;
    private final UserAccountPort userAccountPort;
    private final MembershipDirectoryPort membershipDirectoryPort;

    public SecurityConfig(
            ObjectMapper objectMapper,
            CorsProperties corsProperties,
            JwtTokenService jwtTokenService,
            UserAccountPort userAccountPort,
            MembershipDirectoryPort membershipDirectoryPort) {
        this.objectMapper = objectMapper;
        this.corsProperties = corsProperties;
        this.jwtTokenService = jwtTokenService;
        this.userAccountPort = userAccountPort;
        this.membershipDirectoryPort = membershipDirectoryPort;
    }

    @Bean
    SecurityFilterChain apiSecurityFilterChain(HttpSecurity http) throws Exception {
        JwtAuthenticationFilter jwtAuthenticationFilter =
                new JwtAuthenticationFilter(
                        jwtTokenService, userAccountPort, membershipDirectoryPort);
        return http.csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(corsConfigurationSource(corsProperties)))
                .sessionManagement(
                        session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .headers(headers -> headers.frameOptions(frame -> frame.deny()))
                .authorizeHttpRequests(auth ->
                        auth.requestMatchers(HttpMethod.OPTIONS, "/**")
                                .permitAll()
                                .requestMatchers(PUBLIC_ENDPOINTS)
                                .permitAll()
                                .requestMatchers(HttpMethod.POST, PUBLIC_POST_ENDPOINTS)
                                .permitAll()
                                .anyRequest()
                                .authenticated())
                .exceptionHandling(exceptions ->
                        exceptions
                                .authenticationEntryPoint(
                                        new RestAuthenticationEntryPoint(objectMapper))
                                .accessDeniedHandler(new RestAccessDeniedHandler(objectMapper)))
                .addFilterBefore(
                        jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                .build();
    }

    private static CorsConfigurationSource corsConfigurationSource(CorsProperties properties) {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(properties.allowedOrigins());
        configuration.setAllowedMethods(
                List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(
                List.of("Authorization", "Content-Type", "Accept", "X-Request-Id"));
        configuration.setExposedHeaders(List.of("X-Request-Id", "Content-Disposition", "Location"));
        configuration.setAllowCredentials(false);
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", configuration);
        return source;
    }
}
