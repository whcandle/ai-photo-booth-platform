package com.mg.platform.web.admin;

import com.mg.platform.common.dto.ApiResponse;
import com.mg.platform.service.AdminPointsLedgerService;
import com.mg.platform.web.admin.dto.AdminPointsAdjustRequest;
import com.mg.platform.web.admin.dto.PointsLedgerView;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class AdminPointsLedgerController {
    private final AdminPointsLedgerService adminPointsLedgerService;

    @GetMapping("/api/v1/admin/merchants/{merchantId}/points")
    @PreAuthorize("hasRole('ADMIN') or hasAnyAuthority('*:*:*', 'admin:finance:points:list')")
    public ApiResponse<AdminPointsLedgerService.PagedPointsLedgerView> listMerchantPoints(
            @PathVariable Long merchantId,
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize
    ) {
        try {
            AdminPointsLedgerService.PagedPointsLedger page =
                    adminPointsLedgerService.listByMerchantId(merchantId, pageNum, pageSize);
            List<PointsLedgerView> records = page.records().stream()
                    .map(PointsLedgerView::fromLegacyEntity)
                    .toList();
            return ApiResponse.success(new AdminPointsLedgerService.PagedPointsLedgerView(records, page.total()));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PostMapping("/api/v1/admin/merchants/{merchantId}/points/adjust")
    @PreAuthorize("hasRole('ADMIN') or hasAnyAuthority('*:*:*', 'admin:finance:points:adjust')")
    public ApiResponse<PointsLedgerView> adjustPoints(
            @PathVariable Long merchantId,
            @RequestBody AdminPointsAdjustRequest request
    ) {
        try {
            return ApiResponse.success(PointsLedgerView.fromLegacyEntity(
                    adminPointsLedgerService.adjustPoints(merchantId, request)
            ));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }
}

