package com.mg.platform.web.admin;

import com.mg.platform.common.dto.ApiResponse;
import com.mg.platform.common.dto.DesignerDraftResumeDto;
import com.mg.platform.service.TemplateDesignerService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 设计器草稿查询（与 {@link TemplateDesignerController} 同前缀，按 query 与 /drafts/{id} 区分）。
 */
@RestController
@RequestMapping("/api/v1/admin/designer")
@RequiredArgsConstructor
public class TemplateDraftAdminController {

    private final TemplateDesignerService designerService;

    /**
     * 查询指定模板 + 基线下、指定状态的最新一条记录（默认 DRAFT）。
     * {@code status=PUBLISHED} 时取该基线下最近一条已发布草稿快照，供 ACTIVE 只读页「克隆」时恢复 editorStateJson。
     * 无匹配时 data 为 null。
     */
    @GetMapping(value = "/drafts", params = {"templateId", "baseVersionId"})
    public ApiResponse<DesignerDraftResumeDto> listDraftsByTemplateAndBaseVersion(
            @RequestParam Long templateId,
            @RequestParam Long baseVersionId,
            @RequestParam(required = false, defaultValue = "DRAFT") String status
    ) {
        try {
            return ApiResponse.success(
                    designerService.findLatestDraftByTemplateAndBaseVersion(templateId, baseVersionId, status)
                            .orElse(null)
            );
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    /**
     * 同模板下指定状态的最新一条草稿行（不按基线版本过滤）。
     * 克隆时若按「模板+当前基线+ PUBLISHED」查不到（例如发布后快照仍挂旧 base_version_id），可回退到此接口取最近 PUBLISHED。
     */
    @GetMapping("/drafts/latest-by-template")
    public ApiResponse<DesignerDraftResumeDto> listLatestDraftByTemplate(
            @RequestParam Long templateId,
            @RequestParam(required = false, defaultValue = "PUBLISHED") String status
    ) {
        try {
            return ApiResponse.success(
                    designerService.findLatestDraftByTemplateAndStatus(templateId, status).orElse(null)
            );
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }
}
