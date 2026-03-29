package com.mg.platform.web.admin;

import com.mg.platform.common.dto.ApiResponse;
import com.mg.platform.common.dto.PageResponse;
import com.mg.platform.domain.Device;
import com.mg.platform.domain.Activity;
import com.mg.platform.domain.Merchant;
import com.mg.platform.service.AdminMerchantService;
import com.mg.platform.service.MerchantService;
import com.mg.platform.web.admin.dto.MerchantCreateRequest;
import com.mg.platform.web.admin.dto.MerchantUpdateRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api/v1/admin/merchants")
@RequiredArgsConstructor
public class AdminMerchantController {

    private final AdminMerchantService adminMerchantService;
    private final MerchantService merchantService;

    @GetMapping
    public ApiResponse<AdminMerchantService.PagedMerchants> list(
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String code,
            @RequestParam(required = false) String status
    ) {
        try {
            return ApiResponse.success(adminMerchantService.listMerchants(pageNum, pageSize, name, code, status));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @GetMapping("/{id}")
    public ApiResponse<Merchant> get(@PathVariable Long id) {
        try {
            Optional<Merchant> found = adminMerchantService.getMerchant(id);
            if (found.isEmpty()) {
                return ApiResponse.error("Merchant not found");
            }
            return ApiResponse.success(found.get());
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PostMapping
    public ApiResponse<Merchant> create(@RequestBody MerchantCreateRequest request) {
        try {
            return ApiResponse.success(adminMerchantService.createMerchant(request));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping("/{id}")
    public ApiResponse<Merchant> update(@PathVariable Long id, @RequestBody MerchantUpdateRequest request) {
        try {
            return ApiResponse.success(adminMerchantService.updateMerchant(id, request));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PostMapping("/{id}/enable")
    public ApiResponse<Merchant> enable(@PathVariable Long id) {
        try {
            return ApiResponse.success(adminMerchantService.enableMerchant(id));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PostMapping("/{id}/disable")
    public ApiResponse<Merchant> disable(@PathVariable Long id) {
        try {
            return ApiResponse.success(adminMerchantService.disableMerchant(id));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * Phase B: admin-side merchant device ownership management.
     * Reuses MerchantService to avoid duplicated business logic.
     */
    @GetMapping("/{merchantId}/devices")
    public ApiResponse<List<Device>> listMerchantDevices(@PathVariable Long merchantId) {
        try {
            return ApiResponse.success(merchantService.getMerchantDevices(merchantId));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PostMapping("/{merchantId}/devices")
    public ApiResponse<Device> createMerchantDevice(
            @PathVariable Long merchantId,
            @RequestBody MerchantService.CreateDeviceRequest request
    ) {
        try {
            return ApiResponse.success(merchantService.createDevice(merchantId, request));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * Phase B: admin-side merchant activity supervision.
     * Reuses MerchantService paging/query logic and authorization checks.
     */
    @GetMapping("/{merchantId}/activities")
    public ApiResponse<PageResponse<MerchantService.ActivityListItemDto>> listMerchantActivities(
            @PathVariable Long merchantId,
            @RequestParam(required = false) String q,
            @RequestParam(required = false, defaultValue = "ALL") String status,
            @RequestParam(required = false, defaultValue = "0") int page,
            @RequestParam(required = false, defaultValue = "20") int size,
            @RequestParam(required = false, defaultValue = "updatedAt") String sort,
            @RequestParam(required = false, defaultValue = "desc") String direction
    ) {
        try {
            return ApiResponse.success(
                    merchantService.getMerchantActivitiesPage(merchantId, q, status, page, size, sort, direction));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * Platform-side activity supervision (admin).
     * Pure read endpoints that reuse MerchantService business logic.
     */
    @GetMapping("/{merchantId}/activities/{activityId}")
    public ApiResponse<Activity> getMerchantActivity(
            @PathVariable Long merchantId,
            @PathVariable Long activityId
    ) {
        try {
            // merchantId used for routing/intent; authorization still happens by activity ownership in MerchantService
            return ApiResponse.success(merchantService.getActivityById(activityId));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @GetMapping("/{merchantId}/activities/{activityId}/template-versions")
    public ApiResponse<List<MerchantService.ActivityBoundTemplateVersionDto>> getMerchantActivityTemplateVersions(
            @PathVariable Long merchantId,
            @PathVariable Long activityId
    ) {
        try {
            return ApiResponse.success(merchantService.getActivityBoundTemplateVersions(activityId));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @GetMapping("/{merchantId}/activities/{activityId}/devices")
    public ApiResponse<List<MerchantService.ActivityDeviceDto>> getMerchantActivityDevices(
            @PathVariable Long merchantId,
            @PathVariable Long activityId
    ) {
        try {
            return ApiResponse.success(merchantService.getActivityDevices(activityId));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }
}
