package com.mg.platform.web.admin;

import com.mg.platform.common.dto.ApiResponse;
import com.mg.platform.domain.Device;
import com.mg.platform.service.AdminDeviceService;
import com.mg.platform.web.admin.dto.AdminDeviceBindMerchantRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin/devices")
@RequiredArgsConstructor
public class AdminDeviceController {

    private final AdminDeviceService adminDeviceService;

    @GetMapping
    public ApiResponse<AdminDeviceService.PagedDevices> list(
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(required = false) Long merchantId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String deviceCode,
            @RequestParam(required = false) Boolean merchantUnassigned
    ) {
        try {
            return ApiResponse.success(
                    adminDeviceService.listDevices(pageNum, pageSize, merchantId, status, deviceCode, merchantUnassigned));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping("/{deviceId}/bind-merchant")
    public ApiResponse<Device> bindMerchant(
            @PathVariable Long deviceId,
            @RequestBody AdminDeviceBindMerchantRequest request
    ) {
        try {
            return ApiResponse.success(adminDeviceService.bindMerchant(deviceId, request.getMerchantId()));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping("/{deviceId}/unbind-merchant")
    public ApiResponse<Device> unbindMerchant(@PathVariable Long deviceId) {
        try {
            return ApiResponse.success(adminDeviceService.unbindMerchant(deviceId));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }
}
