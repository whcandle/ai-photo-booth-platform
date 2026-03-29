package com.mg.platform.web.admin;

import com.mg.platform.common.dto.ApiResponse;
import com.mg.platform.service.AdminPaymentsService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class AdminPaymentsController {
    private final AdminPaymentsService adminPaymentsService;

    @GetMapping("/api/v1/admin/merchants/{merchantId}/payments")
    public ApiResponse<AdminPaymentsService.PagedPayments> listByMerchant(
            @PathVariable Long merchantId,
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize
    ) {
        try {
            return ApiResponse.success(adminPaymentsService.listByMerchantId(merchantId, pageNum, pageSize));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @GetMapping("/api/v1/admin/payments/{id}")
    public ApiResponse<AdminPaymentsService.PaymentDetailDto> getById(@PathVariable Long id) {
        try {
            return adminPaymentsService.getById(id)
                    .map(ApiResponse::success)
                    .orElseGet(() -> ApiResponse.error("Payment not found"));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }
}

