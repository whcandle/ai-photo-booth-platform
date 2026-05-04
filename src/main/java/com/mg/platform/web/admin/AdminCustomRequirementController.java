package com.mg.platform.web.admin;

import com.mg.platform.common.dto.ApiResponse;
import com.mg.platform.service.AdminCustomRequirementService;
import com.mg.platform.web.admin.dto.CustomRequirementRequest;
import com.mg.platform.web.admin.dto.CustomRequirementStatusRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/request/customReq")
@RequiredArgsConstructor
public class AdminCustomRequirementController {
    private final AdminCustomRequirementService requirementService;

    @GetMapping("/list")
    @PreAuthorize("hasRole('ADMIN') or hasAnyAuthority('*:*:*', 'admin:request:list')")
    public ApiResponse<AdminCustomRequirementService.PagedCustomRequirementsView> list(
            @RequestParam(required = false) Long merchantId,
            @RequestParam(required = false) String reqType,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize
    ) {
        try {
            return ApiResponse.success(requirementService.list(merchantId, reqType, status, pageNum, pageSize));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN') or hasAnyAuthority('*:*:*', 'admin:request:add')")
    public ApiResponse<Boolean> add(@RequestBody CustomRequirementRequest request) {
        try {
            return ApiResponse.success(requirementService.add(request));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping
    @PreAuthorize("hasRole('ADMIN') or hasAnyAuthority('*:*:*', 'admin:request:edit')")
    public ApiResponse<Boolean> edit(@RequestBody CustomRequirementRequest request) {
        try {
            return ApiResponse.success(requirementService.edit(request));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @DeleteMapping("/{reqId}")
    @PreAuthorize("hasRole('ADMIN') or hasAnyAuthority('*:*:*', 'admin:request:remove')")
    public ApiResponse<Boolean> remove(@PathVariable Long reqId) {
        try {
            return ApiResponse.success(requirementService.remove(reqId));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping("/changeStatus")
    @PreAuthorize("hasRole('ADMIN') or hasAnyAuthority('*:*:*', 'admin:request:status')")
    public ApiResponse<Boolean> changeStatus(@RequestBody CustomRequirementStatusRequest request) {
        try {
            return ApiResponse.success(requirementService.changeStatus(request.getReqId(), request.getStatus()));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }
}
