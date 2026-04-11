package com.mg.platform.web.admin;

import com.mg.platform.common.dto.ApiResponse;
import com.mg.platform.domain.TemplateType;
import com.mg.platform.service.TemplateTypeAdminService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/template-types")
@RequiredArgsConstructor
public class AdminTemplateTypeController {

    private final TemplateTypeAdminService templateTypeAdminService;

    @GetMapping
    public ApiResponse<List<TemplateType>> list(
            @RequestParam(required = false) Boolean enabledOnly
    ) {
        try {
            return ApiResponse.success(templateTypeAdminService.listNotDeleted(enabledOnly));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @GetMapping("/strategy-options")
    public ApiResponse<List<TemplateTypeAdminService.StrategyOption>> listStrategyOptions() {
        try {
            return ApiResponse.success(templateTypeAdminService.listStrategyOptions());
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PostMapping
    public ApiResponse<TemplateType> create(@RequestBody TemplateTypeAdminService.CreateTemplateTypeRequest request) {
        try {
            return ApiResponse.success(templateTypeAdminService.create(request));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping("/{id}")
    public ApiResponse<TemplateType> update(
            @PathVariable Long id,
            @RequestBody TemplateTypeAdminService.UpdateTemplateTypeRequest request
    ) {
        try {
            return ApiResponse.success(templateTypeAdminService.update(id, request));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @RequestMapping(value = "/{id}/enable", method = { RequestMethod.PUT, RequestMethod.PATCH })
    public ApiResponse<TemplateType> setEnabled(
            @PathVariable Long id,
            @RequestBody EnableTemplateTypeBody body
    ) {
        try {
            boolean en = body != null && body.isEnabled();
            return ApiResponse.success(templateTypeAdminService.setEnabled(id, en));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        try {
            templateTypeAdminService.softDelete(id);
            return ApiResponse.success(null);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 上传/覆盖模板类型默认基线包（MVP）：仅管理员使用。
     * multipart 字段名：file
     */
    @PostMapping("/{id}/default-package")
    public ApiResponse<TemplateType> uploadDefaultPackage(
            @PathVariable Long id,
            @RequestParam("file") MultipartFile file
    ) {
        try {
            return ApiResponse.success(templateTypeAdminService.uploadDefaultPackage(id, file));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @Data
    public static class EnableTemplateTypeBody {
        private boolean enabled;
    }
}
