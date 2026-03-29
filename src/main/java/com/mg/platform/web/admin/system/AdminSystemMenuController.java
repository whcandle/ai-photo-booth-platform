package com.mg.platform.web.admin.system;

import com.mg.platform.common.dto.ApiResponse;
import com.mg.platform.domain.system.SysMenu;
import com.mg.platform.repo.system.SysMenuRepository;
import com.mg.platform.service.system.AdminSystemMenuService;
import com.mg.platform.web.admin.system.dto.MenuCreateRequest;
import com.mg.platform.web.admin.system.dto.MenuUpdateRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api/v1/admin/system/menus")
@RequiredArgsConstructor
public class AdminSystemMenuController {
    private final AdminSystemMenuService menuService;
    private final SysMenuRepository sysMenuRepository;

    @GetMapping
    public ApiResponse<AdminSystemMenuService.PagedMenus> list(
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(required = false) String menuName,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String menuType
    ) {
        try {
            return ApiResponse.success(menuService.listMenus(pageNum, pageSize, menuName, status, menuType));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @GetMapping("/{menuId}")
    public ApiResponse<SysMenu> get(@PathVariable Long menuId) {
        try {
            Optional<SysMenu> menu = menuService.getMenu(menuId);
            if (menu.isEmpty()) {
                return ApiResponse.error("Menu not found");
            }
            return ApiResponse.success(menu.get());
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @GetMapping("/tree")
    public ApiResponse<List<SysMenu>> tree() {
        try {
            return ApiResponse.success(menuService.listAllActiveMenus());
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PostMapping
    public ApiResponse<SysMenu> create(@RequestBody MenuCreateRequest request) {
        try {
            SysMenu menu = new SysMenu();
            menu.setMenuName(request.getMenuName());
            menu.setParentId(request.getParentId());
            menu.setOrderNum(request.getOrderNum() == null ? 0 : request.getOrderNum());
            menu.setPath(request.getPath());
            menu.setComponent(request.getComponent());
            menu.setMenuType(request.getMenuType());
            menu.setVisible(request.getVisible());
            menu.setStatus(request.getStatus());
            menu.setPerms(request.getPerms());
            menu.setIcon(request.getIcon());
            menu.setRemark(request.getRemark());

            SysMenu created = menuService.createMenu(menu);
            return ApiResponse.success(created);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping("/{menuId}")
    public ApiResponse<SysMenu> update(@PathVariable Long menuId, @RequestBody MenuUpdateRequest request) {
        try {
            SysMenu menu = new SysMenu();
            menu.setMenuName(request.getMenuName());
            menu.setParentId(request.getParentId());
            menu.setOrderNum(request.getOrderNum() == null ? 0 : request.getOrderNum());
            menu.setPath(request.getPath());
            menu.setComponent(request.getComponent());
            menu.setMenuType(request.getMenuType());
            menu.setVisible(request.getVisible());
            menu.setStatus(request.getStatus());
            menu.setPerms(request.getPerms());
            menu.setIcon(request.getIcon());
            menu.setRemark(request.getRemark());

            SysMenu updated = menuService.updateMenu(menuId, menu);
            return ApiResponse.success(updated);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @DeleteMapping("/{menuId}")
    public ApiResponse<Boolean> delete(@PathVariable Long menuId) {
        try {
            menuService.deleteMenu(menuId);
            return ApiResponse.success(true);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }
}

