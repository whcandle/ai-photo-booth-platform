package com.mg.platform.web.admin;

import com.mg.platform.common.dto.ApiResponse;
import com.mg.platform.domain.TemplateDraft;
import com.mg.platform.domain.TemplateDraftAsset;
import com.mg.platform.service.TemplateDesignerService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/designer")
@RequiredArgsConstructor
public class TemplateDesignerController {
    private final TemplateDesignerService designerService;

    // 5.1 草稿管理

    @PostMapping("/drafts")
    public ApiResponse<TemplateDraft> createDraft(@RequestBody TemplateDesignerService.CreateDraftRequest request) {
        try {
            TemplateDraft draft = designerService.createDraft(request);
            return ApiResponse.success(draft);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @GetMapping("/drafts/{id}")
    public ResponseEntity<ApiResponse<TemplateDraft>> getDraft(@PathVariable Long id) {
        try {
            TemplateDraft draft = designerService.getDraft(id);
            return ResponseEntity.ok(ApiResponse.success(draft));
        } catch (Exception e) {
            if (e.getMessage() != null && e.getMessage().contains("not found")) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(ApiResponse.error(e.getMessage()));
            }
            return ResponseEntity.badRequest()
                    .body(ApiResponse.error(e.getMessage()));
        }
    }

    @PutMapping("/drafts/{id}")
    public ApiResponse<TemplateDraft> updateDraft(
            @PathVariable Long id,
            @RequestBody TemplateDesignerService.UpdateDraftRequest request
    ) {
        try {
            TemplateDraft draft = designerService.updateDraft(id, request);
            return ApiResponse.success(draft);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    // 5.2 资产上传

    @PostMapping("/drafts/{id}/assets")
    public ApiResponse<TemplateDraftAsset> uploadAsset(
            @PathVariable Long id,
            @RequestParam("file") MultipartFile file
    ) {
        try {
            TemplateDraftAsset asset = designerService.uploadAsset(id, file);
            return ApiResponse.success(asset);
        } catch (IOException e) {
            return ApiResponse.error("File upload failed: " + e.getMessage());
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @GetMapping("/drafts/{id}/assets")
    public ApiResponse<List<TemplateDraftAsset>> listAssets(@PathVariable Long id) {
        try {
            List<TemplateDraftAsset> assets = designerService.listAssets(id);
            return ApiResponse.success(assets);
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    // 5.3 预览

    @PostMapping("/drafts/{id}/preview")
    public ApiResponse<TemplateDesignerService.PreviewResponse> previewDraft(@PathVariable Long id) {
        try {
            TemplateDesignerService.PreviewResponse response = designerService.previewDraft(id);
            return ApiResponse.success(response);
        } catch (IOException e) {
            return ApiResponse.error("Preview generation failed: " + e.getMessage());
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    // 5.4 发布

    @PostMapping("/drafts/{id}/publish")
    public ApiResponse<TemplateDesignerService.PublishResponse> publishDraft(
            @PathVariable Long id,
            @RequestBody TemplateDesignerService.PublishRequest request
    ) {
        try {
            TemplateDesignerService.PublishResponse response = designerService.publishDraft(id, request);
            return ApiResponse.success(response);
        } catch (IOException e) {
            return ApiResponse.error("Publish failed: " + e.getMessage());
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }
}
