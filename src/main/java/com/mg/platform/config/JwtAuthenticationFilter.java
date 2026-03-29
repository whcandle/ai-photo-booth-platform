package com.mg.platform.config;

import com.mg.platform.common.util.JwtUtil;
import com.mg.platform.security.PlatformUserDetails;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Collections;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class JwtAuthenticationFilter extends OncePerRequestFilter {
    private final JwtUtil jwtUtil;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        final String authHeader = request.getHeader("Authorization");

        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        try {
            final String requestUri = request.getRequestURI();
            final String jwt = authHeader.substring(7);
            final String email = jwtUtil.extractEmail(jwt);
            final String role = jwtUtil.extractRole(jwt);

            if (email != null && role != null && SecurityContextHolder.getContext().getAuthentication() == null) {
                final boolean tokenValid = jwtUtil.validateToken(jwt, email);
                if (tokenValid) {
                    List<SimpleGrantedAuthority> authorities = Collections.singletonList(new SimpleGrantedAuthority("ROLE_" + role));
                    Long merchantId = jwtUtil.extractMerchantId(jwt);
                    PlatformUserDetails principal = new PlatformUserDetails(email, merchantId, authorities);

                    UsernamePasswordAuthenticationToken authToken = new UsernamePasswordAuthenticationToken(
                            principal,
                            null,
                            authorities
                    );
                    authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    SecurityContextHolder.getContext().setAuthentication(authToken);
                    if (requestUri != null && requestUri.startsWith("/api/v1/admin/")) {
                        log.info("Admin JWT authenticated: uri={}, email={}, role={}, authorities={}", requestUri, email, role, authorities);
                    } else {
                        log.debug("JWT authenticated: uri={}, email={}, role={}, authorities={}", requestUri, email, role, authorities);
                    }
                } else {
                    if (requestUri != null && requestUri.startsWith("/api/v1/admin/")) {
                        log.error("Admin JWT invalid: uri={}, email={}, role={}, tokenValid={}", requestUri, email, role, tokenValid);
                    } else {
                        log.warn("JWT invalid: uri={}, email={}, role={}, tokenValid={}", requestUri, email, role, tokenValid);
                    }
                }
            } else if (SecurityContextHolder.getContext().getAuthentication() != null) {
                log.debug("SecurityContext already has authentication, skipping JWT: uri={}", request.getRequestURI());
            } else {
                if (requestUri != null && requestUri.startsWith("/api/v1/admin/")) {
                    log.error("Admin JWT extracted null fields: uri={}, email={}, role={}", requestUri, email, role);
                } else {
                    log.warn("JWT extracted null fields: uri={}, email={}, role={}", request.getRequestURI(), email, role);
                }
            }
        } catch (Exception e) {
            log.error("Cannot set user authentication: uri={}, error={}", request.getRequestURI(), e.toString(), e);
            // 继续执行，让 Spring Security 处理未认证的请求
        }

        filterChain.doFilter(request, response);
    }
}
