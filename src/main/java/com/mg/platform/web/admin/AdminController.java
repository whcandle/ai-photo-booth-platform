package com.mg.platform.web.admin;

import com.mg.platform.common.dto.ApiResponse;
import com.mg.platform.domain.Template;
import com.mg.platform.domain.TemplateVersion;
import com.mg.platform.service.AdminService;
import com.mg.platform.web.admin.dto.AdminTemplateListPageDto;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
public class AdminController {
    private final AdminService adminService;

    /**
     * 不传 {@code page}/{@code size} 时保持旧行为：返回全量 {@link Template} 列表。
     * 传入任一参数则分页，返回 {@link AdminTemplateListPageDto}（轻量 DTO，含 ACTIVE 版本摘要）。
     */
    @GetMapping("/templates")
    public ApiResponse<?> listTemplates(
            @RequestParam(required = false, defaultValue = "false") boolean includeDeleted,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String designerType,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String sortBy,
            @RequestParam(required = false) String sortDir
    ) {
        try {
            if (page != null || size != null) {
                int p = page != null ? page : 0;
                int s = size != null ? size : 20;
                if (p < 0) {
                    p = 0;
                }
                if (s <= 0) {
                    s = 20;
                }
                if (s > 200) {
                    s = 200;
                }
                AdminTemplateListPageDto dto =
                        adminService.listTemplatesPage(
                                includeDeleted,
                                p,
                                s,
                                search,
                                type,
                                designerType,
                                status,
                                sortBy,
                                sortDir);
                return ApiResponse.success(dto);
            }
            List<Template> templates = adminService.getAllTemplates(includeDeleted);
            return ApiResponse.success(templates);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 返回 {@link com.mg.platform.domain.Template}；其中 {@code designerStrategyKey} 为 transient，
     * 等于 {@code template_types.strategy_key}（经 {@code designerType} code 解析），供设计器 UI 与 Registry 对齐。
     */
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

    /** 发布新版本：{@code package_object_key} 必填（可解析为 OSS key）；{@code package_url} 可选，缺省时服务端尝试预签名写入。 */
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

    /**
     * 上传模板包 ZIP 到 OSS，不落库；返回 {@code packageObjectKey}、{@code checksum}，再调用
     * {@code POST .../versions} 创建版本（通常只传 version + packageObjectKey + checksum + manifestJson）。
     * multipart：{@code file}、表单字段 {@code version}（与包内 manifest 校验一致）。
     */
    @PostMapping("/templates/{templateId}/package-upload")
    public ApiResponse<AdminService.PackageUploadResult> uploadTemplatePackageStaging(
            @PathVariable Long templateId,
            @RequestParam("version") String version,
            @RequestParam("file") MultipartFile file
    ) {
        try {
            if (file == null || file.isEmpty()) {
                return ApiResponse.error("file is required");
            }
            AdminService.PackageUploadResult result =
                    adminService.uploadTemplatePackageZipStaging(templateId, version, file.getBytes());
            return ApiResponse.success(result);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 上传模板包 ZIP 到 OSS，并回写该版本的 {@code package_object_key}（及预签名 {@code package_url}、checksum）。
     * multipart 字段名：{@code file}。需 {@code object-storage.type=oss} 且配置 OSS 凭证。
     */
    @PostMapping("/templates/{templateId}/versions/{versionId}/package-zip")
    public ApiResponse<TemplateVersion> uploadTemplateVersionPackageZip(
            @PathVariable Long templateId,
            @PathVariable Long versionId,
            @RequestParam("file") MultipartFile file
    ) {
        try {
            if (file == null || file.isEmpty()) {
                return ApiResponse.error("file is required");
            }
            TemplateVersion version =
                    adminService.uploadTemplateVersionPackageZip(templateId, versionId, file.getBytes());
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

    /**
     * Read-only helper for console: return manifest.json from template type default baseline package.
     */
    @GetMapping("/templates/{templateId}/default-baseline-manifest")
    public ApiResponse<AdminService.DefaultBaselineManifestDto> getTemplateDefaultBaselineManifest(
            @PathVariable Long templateId
    ) {
        try {
            AdminService.DefaultBaselineManifestDto dto =
                    adminService.getTemplateDefaultBaselineManifest(templateId);
            return ApiResponse.success(dto);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 补全旧版本 {@code package_object_key}：对 key 为空且 {@code package_url} 为 http(s) 的行，按 URL path 写入 key。
     * 默认 {@code dryRun=true}；单段 path（无 {@code '/'}) 默认跳过，除非 {@code allowSingleSegmentKey=true}。
     */
    @PostMapping("/maintenance/backfill-template-version-package-object-keys")
    public ApiResponse<AdminService.PackageObjectKeyBackfillResult> backfillTemplateVersionPackageObjectKeys(
            @RequestParam(required = false, defaultValue = "true") boolean dryRun,
            @RequestParam(required = false, defaultValue = "false") boolean allowSingleSegmentKey
    ) {
        try {
            AdminService.PackageObjectKeyBackfillResult result =
                    adminService.backfillMissingPackageObjectKeys(dryRun, allowSingleSegmentKey);
            return ApiResponse.success(result);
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
