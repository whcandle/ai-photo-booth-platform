package com.mg.platform.web.admin;

import com.mg.platform.common.dto.ApiResponse;
import com.mg.platform.domain.MerchantSubscription;
import com.mg.platform.service.AdminMerchantSubscriptionService;
import com.mg.platform.web.admin.dto.AdminMerchantSubscriptionCreateRequest;
import com.mg.platform.web.admin.dto.AdminMerchantSubscriptionUpdateRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class AdminMerchantSubscriptionController {
    private final AdminMerchantSubscriptionService adminMerchantSubscriptionService;

    @GetMapping("/api/v1/admin/merchants/{merchantId}/subscriptions")
    public ApiResponse<AdminMerchantSubscriptionService.PagedSubscriptions> listByMerchant(
            @PathVariable Long merchantId,
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize
    ) {
        try {
            return ApiResponse.success(adminMerchantSubscriptionService.listByMerchantId(merchantId, pageNum, pageSize));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @GetMapping("/api/v1/admin/subscriptions/{id}")
    public ApiResponse<MerchantSubscription> getById(@PathVariable Long id) {
        try {
            return adminMerchantSubscriptionService.getById(id)
                    .map(ApiResponse::success)
                    .orElseGet(() -> ApiResponse.error("Subscription not found"));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PostMapping("/api/v1/admin/merchants/{merchantId}/subscriptions")
    public ApiResponse<MerchantSubscription> create(
            @PathVariable Long merchantId,
            @RequestBody AdminMerchantSubscriptionCreateRequest request
    ) {
        try {
            return ApiResponse.success(adminMerchantSubscriptionService.createForMerchant(merchantId, request));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping("/api/v1/admin/subscriptions/{id}")
    public ApiResponse<MerchantSubscription> update(
            @PathVariable Long id,
            @RequestBody AdminMerchantSubscriptionUpdateRequest request
    ) {
        try {
            return ApiResponse.success(adminMerchantSubscriptionService.updateById(id, request));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @DeleteMapping("/api/v1/admin/subscriptions/{id}")
    public ApiResponse<Boolean> delete(@PathVariable Long id) {
        try {
            adminMerchantSubscriptionService.deleteById(id);
            return ApiResponse.success(true);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }
}

