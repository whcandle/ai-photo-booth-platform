package com.mg.platform.web.admin;

import com.mg.platform.common.dto.ApiResponse;
import com.mg.platform.domain.Template;
import com.mg.platform.domain.TemplateVersion;
import com.mg.platform.service.AdminService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
public class AdminController {
    private final AdminService adminService;

    @GetMapping("/templates")
    public ApiResponse<List<Template>> getAllTemplates(
            @RequestParam(required = false, defaultValue = "false") boolean includeDeleted
    ) {
        try {
            List<Template> templates = adminService.getAllTemplates(includeDeleted);
            return ApiResponse.success(templates);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @GetMapping("/templates/{id}")
    public ResponseEntity<ApiResponse<Template>> getTemplate(@PathVariable Long id) {
        try {
            Template template = adminService.getTemplateById(id);
            return ResponseEntity.ok(ApiResponse.success(template));
        } catch (Exception e) {
            if (e.getMessage() != null && e.getMessage().contains("not found")) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(ApiResponse.error(e.getMessage()));
            }
            return ResponseEntity.badRequest()
                    .body(ApiResponse.error(e.getMessage()));
        }
    }

    @PostMapping("/templates")
    public ApiResponse<Template> createTemplate(@RequestBody AdminService.CreateTemplateRequest request) {
        try {
            Template template = adminService.createTemplate(request);
            return ApiResponse.success(template);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @GetMapping("/templates/{templateId}/versions")
    public ApiResponse<List<TemplateVersion>> listTemplateVersions(@PathVariable Long templateId) {
        try {
            List<TemplateVersion> versions = adminService.listTemplateVersions(templateId);
            return ApiResponse.success(versions);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PostMapping("/templates/{templateId}/versions")
    public ApiResponse<TemplateVersion> createVersion(
            @PathVariable Long templateId,
            @RequestBody AdminService.CreateVersionRequest request
    ) {
        try {
            TemplateVersion version = adminService.createTemplateVersion(templateId, request);
            return ApiResponse.success(version);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping("/templates/{templateId}/versions/{versionId}")
    public ApiResponse<TemplateVersion> updateVersion(
            @PathVariable Long templateId,
            @PathVariable Long versionId,
            @RequestBody AdminService.UpdateVersionRequest request
    ) {
        try {
            TemplateVersion version = adminService.updateTemplateVersion(templateId, versionId, request);
            return ApiResponse.success(version);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @DeleteMapping("/templates/{templateId}/versions/{versionId}")
    public ResponseEntity<ApiResponse<String>> deleteVersion(
            @PathVariable Long templateId,
            @PathVariable Long versionId
    ) {
        try {
            adminService.deleteTemplateVersion(templateId, versionId);
            return ResponseEntity.ok(ApiResponse.success("Version deleted successfully"));
        } catch (Exception e) {
            // 如果是 ACTIVE 版本，返回 409 状态码
            if (e.getMessage() != null && e.getMessage().contains("ACTIVE")) {
                return ResponseEntity.status(HttpStatus.CONFLICT)
                        .body(ApiResponse.error(e.getMessage()));
            }
            return ResponseEntity.badRequest()
                    .body(ApiResponse.error(e.getMessage()));
        }
    }

    @PostMapping("/templates/{templateId}/versions/{versionId}/activate")
    public ApiResponse<TemplateVersion> activateVersion(
            @PathVariable Long templateId,
            @PathVariable Long versionId
    ) {
        try {
            TemplateVersion version = adminService.activateTemplateVersion(templateId, versionId);
            return ApiResponse.success(version);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PostMapping("/templates/{id}/delete")
    public ResponseEntity<ApiResponse<String>> deleteTemplate(@PathVariable Long id) {
        try {
            adminService.deleteTemplate(id);
            return ResponseEntity.ok(ApiResponse.success("Template deleted successfully"));
        } catch (Exception e) {
            if (e.getMessage() != null && e.getMessage().contains("not found")) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(ApiResponse.error(e.getMessage()));
            }
            return ResponseEntity.badRequest()
                    .body(ApiResponse.error(e.getMessage()));
        }
    }

    @PostMapping("/templates/{id}/restore")
    public ResponseEntity<ApiResponse<String>> restoreTemplate(@PathVariable Long id) {
        try {
            adminService.restoreTemplate(id);
            return ResponseEntity.ok(ApiResponse.success("Template restored successfully"));
        } catch (Exception e) {
            if (e.getMessage() != null && e.getMessage().contains("not found")) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(ApiResponse.error(e.getMessage()));
            }
            return ResponseEntity.badRequest()
                    .body(ApiResponse.error(e.getMessage()));
        }
    }
}
