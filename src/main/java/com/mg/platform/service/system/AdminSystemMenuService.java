package com.mg.platform.service.system;

import com.mg.platform.domain.system.SysMenu;
import com.mg.platform.repo.system.SysMenuRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AdminSystemMenuService {
    private final SysMenuRepository sysMenuRepository;

    public record PagedMenus(List<SysMenu> records, long total) {}

    public PagedMenus listMenus(Integer pageNum, Integer pageSize, String menuName, String status, String menuType) {
        int pn = (pageNum == null || pageNum < 1) ? 1 : pageNum;
        int ps = (pageSize == null || pageSize < 1) ? 10 : pageSize;

        List<SysMenu> all = sysMenuRepository.findAll().stream()
                .filter(m -> menuName == null || menuName.isBlank() || (m.getMenuName() != null && m.getMenuName().contains(menuName)))
                .filter(m -> status == null || status.isBlank() || status.equals(m.getStatus()))
                .filter(m -> menuType == null || menuType.isBlank() || menuType.equals(m.getMenuType()))
                .sorted(Comparator.comparing(SysMenu::getParentId, Comparator.nullsFirst(Long::compareTo))
                        .thenComparing(SysMenu::getOrderNum, Comparator.nullsFirst(Integer::compareTo)))
                .collect(Collectors.toList());

        long total = all.size();
        int from = Math.min((pn - 1) * ps, all.size());
        int to = Math.min(from + ps, all.size());
        return new PagedMenus(all.subList(from, to), total);
    }

    public SysMenu createMenu(SysMenu menu) {
        menu.setStatus(menu.getStatus() == null || menu.getStatus().isBlank() ? "ACTIVE" : menu.getStatus());
        menu.setVisible(menu.getVisible() == null || menu.getVisible().isBlank() ? "SHOW" : menu.getVisible());
        return sysMenuRepository.save(menu);
    }

    public SysMenu updateMenu(Long menuId, SysMenu menu) {
        SysMenu existing = sysMenuRepository.findById(menuId).orElseThrow(() -> new RuntimeException("Menu not found"));
        existing.setMenuName(menu.getMenuName());
        existing.setParentId(menu.getParentId());
        existing.setOrderNum(menu.getOrderNum());
        existing.setPath(menu.getPath());
        existing.setComponent(menu.getComponent());
        existing.setMenuType(menu.getMenuType());
        existing.setVisible(menu.getVisible());
        existing.setStatus(menu.getStatus());
        existing.setPerms(menu.getPerms());
        existing.setIcon(menu.getIcon());
        existing.setRemark(menu.getRemark());
        return sysMenuRepository.save(existing);
    }

    public void deleteMenu(Long menuId) {
        SysMenu existing = sysMenuRepository.findById(menuId).orElseThrow(() -> new RuntimeException("Menu not found"));
        existing.setStatus("INACTIVE");
        sysMenuRepository.save(existing);
    }

    public Optional<SysMenu> getMenu(Long menuId) {
        return sysMenuRepository.findById(menuId);
    }

    public List<SysMenu> listAllActiveMenus() {
        return sysMenuRepository.findAll().stream()
                .filter(m -> "ACTIVE".equals(m.getStatus()))
                .sorted(Comparator.comparing(SysMenu::getParentId, Comparator.nullsFirst(Long::compareTo))
                        .thenComparing(SysMenu::getOrderNum, Comparator.nullsFirst(Integer::compareTo)))
                .collect(Collectors.toList());
    }

    public void setRoleMenuIds(Long roleId, List<Long> menuIds, AdminSystemRoleService roleService) {
        // roleService is used only to fetch sys_role_menu mapping; kept for backward compatibility if needed
        // actual mapping is implemented in AdminSystemRoleController to keep service responsibilities small.
        throw new UnsupportedOperationException("Use AdminSystemRoleService.setRoleMenuIds in controller layer");
    }
}

