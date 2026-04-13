package com.mg.platform.common.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 设计器可恢复草稿摘要：既可按「模板 + 基线版本 + 状态」查询，也可按「模板 + 状态」取最近一条（见
 * {@link com.mg.platform.web.admin.TemplateDraftAdminController#listLatestDraftByTemplate}）。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class DesignerDraftResumeDto {
    private Long draftId;
    private String editorStateJson;
    /** 与基线 {@link com.mg.platform.domain.TemplateVersion} 是否具备可下载包一致 */
    private boolean basePackageAvailable;
    private LocalDateTime updatedAt;
}
