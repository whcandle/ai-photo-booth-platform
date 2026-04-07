package com.mg.platform.web.admin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 管理端模板列表行 DTO：轻量字段，不含 content_json / package 敏感信息。
 * 缩略图仅 {@link #coverUrl}（与模板一致）；无图时由前端占位。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminTemplateListItemDto {
    private Long id;
    private String code;
    private String name;
    private String type;
    /** {@code template_types.name}，无字典行时回退为 designerType code */
    private String designerTypeName;
    private String status;
    /** 模板封面 URL；列表与「预览」同源，可为 null */
    private String coverUrl;
    private String createdByName;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    /** 无 ACTIVE 版本时为 null */
    private AdminTemplateActiveVersionDto activeVersion;

    /** 软删时间；null 表示未删除 */
    private LocalDateTime deletedAt;
}
