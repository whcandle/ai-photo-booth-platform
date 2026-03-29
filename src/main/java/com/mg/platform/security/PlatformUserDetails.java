package com.mg.platform.security;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;

/**
 * JWT 认证主体：保留 email（作为 username）、可选 merchantId、以及角色 authorities。
 * {@link org.springframework.security.core.Authentication#getName()} 仍为 email，兼容现有按邮箱解析用户的代码。
 */
public class PlatformUserDetails implements UserDetails {

    private final String email;
    private final Long merchantId;
    private final Collection<? extends GrantedAuthority> authorities;

    public PlatformUserDetails(
            String email,
            Long merchantId,
            Collection<? extends GrantedAuthority> authorities
    ) {
        this.email = email;
        this.merchantId = merchantId;
        this.authorities = authorities;
    }

    public Long getMerchantId() {
        return merchantId;
    }

    public boolean isAdmin() {
        return authorities.stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public String getPassword() {
        return null;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return true;
    }
}
