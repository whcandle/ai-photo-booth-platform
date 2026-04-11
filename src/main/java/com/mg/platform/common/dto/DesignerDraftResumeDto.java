package com.mg.platform.common.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 设计器按模板 + 基线版本查询可恢复草稿（用于前端恢复 editorStateJson / Canvas 等）。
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
