package com.mg.platform.web.admin.system;

import com.mg.platform.common.dto.ApiResponse;
import com.mg.platform.domain.system.SysRole;
import com.mg.platform.domain.system.SysRoleMenu;
import com.mg.platform.domain.system.SysRoleMenuId;
import com.mg.platform.repo.system.SysMenuRepository;
import com.mg.platform.repo.system.SysRoleMenuRepository;
import com.mg.platform.repo.system.SysRoleRepository;
import com.mg.platform.service.system.AdminSystemRoleService;
import com.mg.platform.web.admin.system.dto.RoleCreateRequest;
import com.mg.platform.web.admin.system.dto.RoleMenuIdsRequest;
import com.mg.platform.web.admin.system.dto.RoleUpdateRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api/v1/admin/system/roles")
@RequiredArgsConstructor
public class AdminSystemRoleController {
    private final AdminSystemRoleService roleService;
    private final SysRoleRepository sysRoleRepository;
    private final SysMenuRepository sysMenuRepository;
    private final SysRoleMenuRepository roleMenuRepository;

    @GetMapping
    public ApiResponse<AdminSystemRoleService.PagedRoles> list(
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(required = false) String roleName,
            @RequestParam(required = false) String status
    ) {
        try {
            return ApiResponse.success(roleService.listRoles(pageNum, pageSize, roleName, status));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @GetMapping("/all")
    public ApiResponse<List<SysRole>> listAll() {
        try {
            return ApiResponse.success(roleService.listAllRoles());
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @GetMapping("/{roleId}")
    public ApiResponse<SysRole> get(@PathVariable Long roleId) {
        try {
            Optional<SysRole> role = roleService.getRole(roleId);
            if (role.isEmpty()) {
                return ApiResponse.error("Role not found");
            }
            return ApiResponse.success(role.get());
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @GetMapping("/{roleId}/menuIds")
    public ApiResponse<List<Long>> getRoleMenuIds(@PathVariable Long roleId) {
        try {
            return ApiResponse.success(roleService.getRoleMenuIds(roleId));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PostMapping
    public ApiResponse<SysRole> create(@RequestBody RoleCreateRequest request) {
        try {
            SysRole created = roleService.createRole(
                    request.getRoleName(),
                    request.getRoleKey(),
                    request.getRoleSort(),
                    request.getStatus(),
                    request.getRemark()
            );
            return ApiResponse.success(created);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping("/{roleId}")
    public ApiResponse<SysRole> update(@PathVariable Long roleId, @RequestBody RoleUpdateRequest request) {
        try {
            SysRole updated = roleService.updateRole(
                    roleId,
                    request.getRoleName(),
                    request.getRoleKey(),
                    request.getRoleSort(),
                    request.getStatus(),
                    request.getRemark()
            );
            return ApiResponse.success(updated);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @DeleteMapping("/{roleId}")
    public ApiResponse<Boolean> delete(@PathVariable Long roleId) {
        try {
            roleService.deleteRole(roleId);
            return ApiResponse.success(true);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping("/{roleId}/menuIds")
    @Transactional
    public ApiResponse<Boolean> setRoleMenuIds(@PathVariable Long roleId, @RequestBody RoleMenuIdsRequest request) {
        try {
            // validate role/menu
            if (!sysRoleRepository.existsById(roleId)) {
                return ApiResponse.error("Role not found");
            }

            List<Long> menuIds = request.getMenuIds();
            if (menuIds == null) {
                menuIds = List.of();
            }

            // clear existing mappings
            List<SysRoleMenu> existing = roleMenuRepository.findByRoleId(roleId);
            roleMenuRepository.deleteAll(existing);

            // insert new mappings
            for (Long menuId : menuIds) {
                if (menuId == null) continue;
                if (!sysMenuRepository.existsById(menuId)) {
                    continue;
                }
                SysRoleMenuId id = new SysRoleMenuId();
                id.setRoleId(roleId);
                id.setMenuId(menuId);

                SysRoleMenu rm = new SysRoleMenu();
                rm.setId(id);
                roleMenuRepository.save(rm);
            }

            return ApiResponse.success(true);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }
}

