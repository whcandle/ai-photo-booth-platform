package com.mg.platform.web.admin;

import com.mg.platform.common.dto.ApiResponse;
import com.mg.platform.domain.PointsLedger;
import com.mg.platform.service.AdminPointsLedgerService;
import com.mg.platform.web.admin.dto.AdminPointsAdjustRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class AdminPointsLedgerController {
    private final AdminPointsLedgerService adminPointsLedgerService;

    @GetMapping("/api/v1/admin/merchants/{merchantId}/points")
    public ApiResponse<AdminPointsLedgerService.PagedPointsLedger> listMerchantPoints(
            @PathVariable Long merchantId,
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize
    ) {
        try {
            return ApiResponse.success(adminPointsLedgerService.listByMerchantId(merchantId, pageNum, pageSize));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PostMapping("/api/v1/admin/merchants/{merchantId}/points/adjust")
    public ApiResponse<PointsLedger> adjustPoints(
            @PathVariable Long merchantId,
            @RequestBody AdminPointsAdjustRequest request
    ) {
        try {
            return ApiResponse.success(adminPointsLedgerService.adjustPoints(merchantId, request));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }
}

