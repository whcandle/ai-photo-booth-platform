package com.mg.platform.web.admin.system;

import com.mg.platform.common.dto.ApiResponse;
import com.mg.platform.domain.User;
import com.mg.platform.service.system.AdminSystemUserService;
import com.mg.platform.web.admin.system.dto.ChangeStatusRequest;
import com.mg.platform.web.admin.system.dto.ResetPasswordRequest;
import com.mg.platform.web.admin.system.dto.UserCreateRequest;
import com.mg.platform.web.admin.system.dto.UserUpdateRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Optional;

@RestController
@RequestMapping("/api/v1/admin/system/users")
@RequiredArgsConstructor
public class AdminSystemUserController {
    private final AdminSystemUserService userService;

    @GetMapping
    public ApiResponse<AdminSystemUserService.PagedUsers> list(
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(required = false) String email,
            @RequestParam(required = false) String phone,
            @RequestParam(required = false) String displayName,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String role,
            @RequestParam(required = false) Long merchantId,
            @RequestParam(required = false) Boolean merchantUnassigned
    ) {
        try {
            return ApiResponse.success(
                    userService.listUsers(
                            pageNum, pageSize, email, phone, displayName, status, role, merchantId, merchantUnassigned));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @GetMapping("/{userId}")
    public ApiResponse<User> get(@PathVariable Long userId) {
        try {
            Optional<User> found = userService.getUser(userId);
            if (found.isEmpty()) {
                return ApiResponse.error("User not found");
            }
            return ApiResponse.success(found.get());
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PostMapping
    public ApiResponse<User> create(@RequestBody UserCreateRequest request) {
        try {
            User created = userService.createUser(
                    request.getEmail(),
                    request.getPassword(),
                    request.getDisplayName(),
                    request.getPhone(),
                    request.getRole(),
                    request.getStatus(),
                    request.getMerchantId()
            );
            return ApiResponse.success(created);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping("/{userId}")
    public ApiResponse<User> update(@PathVariable Long userId, @RequestBody UserUpdateRequest request) {
        try {
            User updated = userService.updateUser(
                    userId,
                    request.getDisplayName(),
                    request.getPhone(),
                    request.getRole(),
                    request.getStatus(),
                    request.getMerchantId()
            );
            return ApiResponse.success(updated);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @DeleteMapping("/{userId}")
    public ApiResponse<Boolean> delete(@PathVariable Long userId) {
        try {
            userService.deleteUser(userId);
            return ApiResponse.success(true);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping("/resetPwd")
    public ApiResponse<Boolean> resetPwd(@RequestBody ResetPasswordRequest request) {
        try {
            userService.resetPassword(request.getUserId(), request.getPassword());
            return ApiResponse.success(true);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping("/changeStatus")
    public ApiResponse<Boolean> changeStatus(@RequestBody ChangeStatusRequest request) {
        try {
            userService.changeStatus(request.getUserId(), request.getStatus());
            return ApiResponse.success(true);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }
}

