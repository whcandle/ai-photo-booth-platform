package com.mg.platform.web.admin;

import com.mg.platform.common.dto.ApiResponse;
import com.mg.platform.domain.MerchantSubscription;
import com.mg.platform.service.AdminMerchantSubscriptionService;
import com.mg.platform.web.admin.dto.AdminMerchantSubscriptionCreateRequest;
import com.mg.platform.web.admin.dto.AdminMerchantSubscriptionUpdateRequest;
import com.mg.platform.web.admin.dto.MerchantSubscriptionView;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class AdminMerchantSubscriptionController {
    private final AdminMerchantSubscriptionService adminMerchantSubscriptionService;

    @GetMapping("/api/v1/admin/merchants/{merchantId}/subscriptions")
    public ApiResponse<AdminMerchantSubscriptionService.PagedSubscriptionsView> listByMerchant(
            @PathVariable Long merchantId,
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize
    ) {
        try {
            AdminMerchantSubscriptionService.PagedSubscriptions page =
                    adminMerchantSubscriptionService.listByMerchantId(merchantId, pageNum, pageSize);
            List<MerchantSubscriptionView> records = page.records().stream()
                    .map(MerchantSubscriptionView::fromEntity)
                    .toList();
            return ApiResponse.success(new AdminMerchantSubscriptionService.PagedSubscriptionsView(records, page.total()));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @GetMapping("/api/v1/admin/subscriptions/{id}")
    public ApiResponse<MerchantSubscriptionView> getById(@PathVariable Long id) {
        try {
            return adminMerchantSubscriptionService.getById(id)
                    .map(MerchantSubscriptionView::fromEntity)
                    .map(ApiResponse::success)
                    .orElseGet(() -> ApiResponse.error("Subscription not found"));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PostMapping("/api/v1/admin/merchants/{merchantId}/subscriptions")
    public ApiResponse<MerchantSubscriptionView> create(
            @PathVariable Long merchantId,
            @RequestBody AdminMerchantSubscriptionCreateRequest request
    ) {
        try {
            MerchantSubscription created = adminMerchantSubscriptionService.createForMerchant(merchantId, request);
            return ApiResponse.success(MerchantSubscriptionView.fromEntity(created));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping("/api/v1/admin/subscriptions/{id}")
    public ApiResponse<MerchantSubscriptionView> update(
            @PathVariable Long id,
            @RequestBody AdminMerchantSubscriptionUpdateRequest request
    ) {
        try {
            MerchantSubscription updated = adminMerchantSubscriptionService.updateById(id, request);
            return ApiResponse.success(MerchantSubscriptionView.fromEntity(updated));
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

