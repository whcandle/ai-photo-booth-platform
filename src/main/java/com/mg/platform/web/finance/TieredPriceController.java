package com.mg.platform.web.finance;

import com.mg.platform.common.dto.ApiResponse;
import com.mg.platform.domain.SysTieredPrice;
import com.mg.platform.service.TieredPriceService;
import com.mg.platform.web.finance.dto.TieredPriceChangeStatusRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/finance/tieredPrice")
@RequiredArgsConstructor
public class TieredPriceController {
    private final TieredPriceService tieredPriceService;

    @GetMapping("/list")
    @PreAuthorize("hasRole('ADMIN') or hasAnyAuthority('*:*:*', 'admin:finance:tieredPrice:list')")
    public ApiResponse<List<SysTieredPrice>> list() {
        try {
            return ApiResponse.success(tieredPriceService.list());
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN') or hasAnyAuthority('*:*:*', 'admin:finance:tieredPrice:add')")
    public ApiResponse<Boolean> add(@RequestBody SysTieredPrice request) {
        try {
            return ApiResponse.success(tieredPriceService.add(request));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping
    @PreAuthorize("hasRole('ADMIN') or hasAnyAuthority('*:*:*', 'admin:finance:tieredPrice:edit')")
    public ApiResponse<Boolean> update(@RequestBody SysTieredPrice request) {
        try {
            return ApiResponse.success(tieredPriceService.update(request));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @DeleteMapping("/{priceId}")
    @PreAuthorize("hasRole('ADMIN') or hasAnyAuthority('*:*:*', 'admin:finance:tieredPrice:delete')")
    public ApiResponse<Boolean> delete(@PathVariable Long priceId) {
        try {
            return ApiResponse.success(tieredPriceService.delete(priceId));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping("/changeStatus")
    @PreAuthorize("hasRole('ADMIN') or hasAnyAuthority('*:*:*', 'admin:finance:tieredPrice:changeStatus')")
    public ApiResponse<Boolean> changeStatus(@RequestBody TieredPriceChangeStatusRequest request) {
        try {
            return ApiResponse.success(tieredPriceService.changeStatus(request.getPriceId(), request.getStatus()));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }
}
