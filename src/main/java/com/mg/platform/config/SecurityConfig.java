package com.mg.platform.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
@Slf4j
public class SecurityConfig {
    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                "/api/v1/auth/**",
                                "/swagger-ui.html",
                                "/swagger-ui/**",
                                "/v3/api-docs/**",
                                "/packages/**"  // 允许访问模板包文件（static/packages/ 下的文件通过 /packages/ 访问）
                        ).permitAll()
                        // 设备 API 当前整段 permitAll 的风险（迁移收口时需逐项处理）：
                        // - handshake/heartbeat：依赖 deviceCode+secret，若 secret 泄露则可能被冒名注册/心跳；宜限流、审计、后续改为 mTLS 或短期设备凭证。
                        // - GET .../activities 与 .../templates：已在校验路径内要求 Bearer device token，但入口仍匿名，需依赖 token 不可伪造（与 jwt.secret 强度相关）。
                        // 建议演进：仅对 handshake/heartbeat permitAll，其余改为 authenticated + 专用 DeviceAuthenticationFilter，避免与平台用户 JWT 混用同一 filter 链时误配。
                        .requestMatchers("/api/v1/device/**").permitAll()
                        // AI Resolve API暂时开放
                        .requestMatchers("/api/v1/ai/**").permitAll()
                        .requestMatchers("/storage/**").permitAll()
                        // RBAC：管理端仅 ADMIN，商家端 ADMIN + MERCHANT_OWNER + MERCHANT_STAFF
                        .requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
                        .requestMatchers("/api/v1/merchant/**").hasAnyRole("ADMIN", "MERCHANT_OWNER", "MERCHANT_STAFF")
                        .anyRequest().authenticated()
                )
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((request, response, authException) -> {
                            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
                            log.error("401 Unauthorized: uri={}, auth={}, error={}",
                                    request.getRequestURI(),
                                    auth != null ? auth.getAuthorities() : "null",
                                    authException.toString());
                            response.setStatus(401);
                        })
                        .accessDeniedHandler((request, response, accessDeniedException) -> {
                            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
                            log.error("403 AccessDenied: uri={}, auth={}, error={}",
                                    request.getRequestURI(),
                                    auth != null ? auth.getAuthorities() : "null",
                                    accessDeniedException.toString());
                            response.setStatus(403);
                        })
                );

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(List.of("*"));
        configuration.setAllowedMethods(Arrays.asList("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("*"));
        configuration.setAllowCredentials(false);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
