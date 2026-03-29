package com.mg.platform.service.system;

import com.mg.platform.domain.User;
import com.mg.platform.domain.system.SysMenu;
import com.mg.platform.domain.system.SysRole;
import com.mg.platform.repo.UserRepository;
import com.mg.platform.repo.system.SysMenuRepository;
import com.mg.platform.repo.system.SysRoleMenuRepository;
import com.mg.platform.repo.system.SysRoleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class AdminSystemPermissionService {
    private static final String WILDCARD = "*:*:*";

    private final UserRepository userRepository;
    private final SysRoleRepository sysRoleRepository;
    private final SysMenuRepository sysMenuRepository;
    private final SysRoleMenuRepository sysRoleMenuRepository;

    public List<String> getCurrentUserPermissions() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getName() == null) {
            return List.of();
        }

        String email = auth.getName();
        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null) {
            return List.of();
        }

        // 最小可用策略：ADMIN 直接给全量按钮权限
        if ("ADMIN".equals(user.getRole())) {
            Set<String> perms = new HashSet<>();
            perms.add(WILDCARD);

            List<SysMenu> menus = sysMenuRepository.findAll();
            for (SysMenu menu : menus) {
                if ("ACTIVE".equals(menu.getStatus()) && "F".equals(menu.getMenuType()) && menu.getPerms() != null
                        && !menu.getPerms().isBlank()) {
                    for (String p : menu.getPerms().split(",")) {
                        String trimmed = p.trim();
                        if (!trimmed.isEmpty()) perms.add(trimmed);
                    }
                }
            }
            return new ArrayList<>(perms);
        }

        SysRole role = sysRoleRepository.findByRoleKey(user.getRole()).orElse(null);
        if (role == null) {
            return List.of();
        }

        Set<String> perms = new HashSet<>();
        perms.add(WILDCARD);

        List<String> permStrings = sysRoleMenuRepository.findPermissionPermsByRoleId(role.getId(), "ACTIVE");
        for (String ps : permStrings) {
            if (ps == null || ps.isBlank()) continue;
            for (String p : ps.split(",")) {
                String trimmed = p.trim();
                if (!trimmed.isEmpty()) perms.add(trimmed);
            }
        }

        return new ArrayList<>(perms);
    }
}

