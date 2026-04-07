package com.mg.platform.web.admin.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 列表用：最新 ACTIVE 版本摘要（不含 OSS key / URL）。 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AdminTemplateActiveVersionDto {
    private String version;
    private String checksum;
}
