package com.mg.platform.web.admin;

import com.mg.platform.common.dto.ApiResponse;
import com.mg.platform.service.AdminWithdrawService;
import com.mg.platform.web.admin.dto.WithdrawActionRequest;
import com.mg.platform.web.admin.dto.WithdrawRequestView;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class AdminWithdrawController {
    private final AdminWithdrawService adminWithdrawService;

    @GetMapping("/api/v1/admin/finance/withdrawals")
    @PreAuthorize("hasRole('ADMIN') or hasAnyAuthority('*:*:*', 'admin:finance:withdrawals:list')")
    public ApiResponse<AdminWithdrawService.PagedWithdrawRequestsView> listWithdrawals(
            @RequestParam(required = false) Long merchantId,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize
    ) {
        try {
            return ApiResponse.success(adminWithdrawService.listWithdrawRequests(merchantId, status, pageNum, pageSize));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @GetMapping("/api/v1/admin/finance/withdrawals/{id}")
    @PreAuthorize("hasRole('ADMIN') or hasAnyAuthority('*:*:*', 'admin:finance:withdrawals:detail')")
    public ApiResponse<WithdrawRequestView> getById(@PathVariable Long id) {
        try {
            return adminWithdrawService.getById(id)
                    .map(ApiResponse::success)
                    .orElseGet(() -> ApiResponse.error("Withdraw request not found"));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PostMapping("/api/v1/admin/finance/withdrawals/{id}/approve")
    @PreAuthorize("hasRole('ADMIN') or hasAnyAuthority('*:*:*', 'admin:finance:withdrawals:approve')")
    public ApiResponse<WithdrawRequestView> approve(
            @PathVariable Long id,
            @RequestBody(required = false) WithdrawActionRequest request
    ) {
        try {
            String proofUrl = request == null ? null : request.getProofUrl();
            String remark = request == null ? null : request.getRemark();
            return ApiResponse.success(adminWithdrawService.approve(id, proofUrl, remark));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PostMapping("/api/v1/admin/finance/withdrawals/{id}/reject")
    @PreAuthorize("hasRole('ADMIN') or hasAnyAuthority('*:*:*', 'admin:finance:withdrawals:reject')")
    public ApiResponse<WithdrawRequestView> reject(
            @PathVariable Long id,
            @RequestBody(required = false) WithdrawActionRequest request
    ) {
        try {
            String remark = request == null ? null : request.getRemark();
            return ApiResponse.success(adminWithdrawService.reject(id, remark));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }
}

