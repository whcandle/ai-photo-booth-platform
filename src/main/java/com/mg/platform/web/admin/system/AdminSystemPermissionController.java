package com.mg.platform.web.admin.system;

import com.mg.platform.common.dto.ApiResponse;
import com.mg.platform.service.system.AdminSystemPermissionService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/system")
@RequiredArgsConstructor
public class AdminSystemPermissionController {
    private final AdminSystemPermissionService permissionService;

    @GetMapping("/permissions")
    public ApiResponse<List<String>> getPermissions() {
        try {
            return ApiResponse.success(permissionService.getCurrentUserPermissions());
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }
}

