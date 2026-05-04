package com.mg.platform.web.admin;

import com.mg.platform.common.dto.ApiResponse;
import com.mg.platform.service.AdminPaymentsService;
import com.mg.platform.web.admin.dto.PaymentDetailView;
import com.mg.platform.web.admin.dto.PaymentView;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class AdminPaymentsController {
    private final AdminPaymentsService adminPaymentsService;

    @GetMapping("/api/v1/admin/merchants/{merchantId}/payments")
    @PreAuthorize("hasRole('ADMIN') or hasAnyAuthority('*:*:*', 'admin:finance:bill:list')")
    public ApiResponse<AdminPaymentsService.PagedPaymentsView> listByMerchant(
            @PathVariable Long merchantId,
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize
    ) {
        try {
            AdminPaymentsService.PagedPayments page = adminPaymentsService.listByMerchantId(merchantId, pageNum, pageSize);
            return ApiResponse.success(
                    new AdminPaymentsService.PagedPaymentsView(
                            page.records().stream().map(PaymentView::fromBillRecord).toList(),
                            page.total()
                    )
            );
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @GetMapping("/api/v1/admin/payments/{id}")
    @PreAuthorize("hasRole('ADMIN') or hasAnyAuthority('*:*:*', 'admin:finance:bill:detail')")
    public ApiResponse<PaymentDetailView> getById(@PathVariable Long id) {
        try {
            return adminPaymentsService.getById(id)
                    .map(PaymentDetailView::fromServiceDto)
                    .map(ApiResponse::success)
                    .orElseGet(() -> ApiResponse.error("Payment not found"));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }
}

