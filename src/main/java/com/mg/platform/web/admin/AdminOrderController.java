package com.mg.platform.web.admin;

import com.mg.platform.common.dto.ApiResponse;
import com.mg.platform.service.AdminOrderService;
import com.mg.platform.web.admin.dto.OrderView;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class AdminOrderController {
    private final AdminOrderService adminOrderService;

    @GetMapping("/api/v1/admin/finance/orders")
    @PreAuthorize("hasRole('ADMIN') or hasAnyAuthority('*:*:*', 'admin:finance:orders:list')")
    public ApiResponse<AdminOrderService.PagedOrdersView> listOrders(
            @RequestParam(required = false) Long merchantId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String orderNo,
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize
    ) {
        try {
            return ApiResponse.success(adminOrderService.listOrders(merchantId, status, orderNo, pageNum, pageSize));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @GetMapping("/api/v1/admin/finance/orders/{id}")
    @PreAuthorize("hasRole('ADMIN') or hasAnyAuthority('*:*:*', 'admin:finance:orders:detail')")
    public ApiResponse<OrderView> getById(@PathVariable Long id) {
        try {
            return adminOrderService.getById(id)
                    .map(ApiResponse::success)
                    .orElseGet(() -> ApiResponse.error("Order not found"));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }
}

