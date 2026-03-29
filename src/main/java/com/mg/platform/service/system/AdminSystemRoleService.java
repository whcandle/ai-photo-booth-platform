package com.mg.platform.service.system;

import com.mg.platform.domain.system.SysRole;
import com.mg.platform.repo.system.SysRoleMenuRepository;
import com.mg.platform.repo.system.SysRoleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AdminSystemRoleService {
    private final SysRoleRepository sysRoleRepository;
    private final SysRoleMenuRepository sysRoleMenuRepository;

    public record PagedRoles(List<SysRole> records, long total) {}

    public PagedRoles listRoles(Integer pageNum, Integer pageSize, String roleName, String status) {
        int pn = (pageNum == null || pageNum < 1) ? 1 : pageNum;
        int ps = (pageSize == null || pageSize < 1) ? 10 : pageSize;

        List<SysRole> all = sysRoleRepository.findAll().stream()
                .filter(r -> roleName == null || roleName.isBlank() || (r.getRoleName() != null && r.getRoleName().contains(roleName)))
                .filter(r -> status == null || status.isBlank() || status.equals(r.getStatus()))
                .sorted((a, b) -> Integer.compare(b.getRoleSort(), a.getRoleSort()))
                .collect(Collectors.toList());

        long total = all.size();
        int from = Math.min((pn - 1) * ps, all.size());
        int to = Math.min(from + ps, all.size());
        return new PagedRoles(all.subList(from, to), total);
    }

    public List<SysRole> listAllRoles() {
        return sysRoleRepository.findAll().stream()
                .filter(r -> "ACTIVE".equals(r.getStatus()))
                .collect(Collectors.toList());
    }

    public SysRole createRole(String roleName, String roleKey, Integer roleSort, String status, String remark) {
        sysRoleRepository.findByRoleKey(roleKey).ifPresent(r -> {
            throw new RuntimeException("RoleKey already exists");
        });

        SysRole role = new SysRole();
        role.setRoleName(roleName);
        role.setRoleKey(roleKey);
        role.setRoleSort(roleSort == null ? 0 : roleSort);
        role.setStatus(status == null || status.isBlank() ? "ACTIVE" : status);
        role.setRemark(remark);
        return sysRoleRepository.save(role);
    }

    public SysRole updateRole(Long roleId, String roleName, String roleKey, Integer roleSort, String status, String remark) {
        SysRole role = sysRoleRepository.findById(roleId).orElseThrow(() -> new RuntimeException("Role not found"));
        // roleKey update: rely on unique constraint in sys_roles
        role.setRoleName(roleName);
        role.setRoleKey(roleKey);
        role.setRoleSort(roleSort == null ? role.getRoleSort() : roleSort);
        role.setStatus(status == null || status.isBlank() ? role.getStatus() : status);
        role.setRemark(remark);
        return sysRoleRepository.save(role);
    }

    public void deleteRole(Long roleId) {
        SysRole role = sysRoleRepository.findById(roleId).orElseThrow(() -> new RuntimeException("Role not found"));
        role.setStatus("INACTIVE");
        sysRoleRepository.save(role);
    }

    public void changeStatus(Long roleId, String status) {
        SysRole role = sysRoleRepository.findById(roleId).orElseThrow(() -> new RuntimeException("Role not found"));
        role.setStatus(status);
        sysRoleRepository.save(role);
    }

    public Optional<SysRole> getRole(Long roleId) {
        return roleId == null ? Optional.empty() : sysRoleRepository.findById(roleId);
    }

    public List<Long> getRoleMenuIds(Long roleId) {
        return sysRoleMenuRepository.findByRoleId(roleId).stream()
                .map(rm -> rm.getId().getMenuId())
                .collect(Collectors.toList());
    }
}

