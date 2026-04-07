package com.mg.platform.web.admin.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AdminTemplateListPageDto {
    private List<AdminTemplateListItemDto> content;
    private long totalElements;
    private int totalPages;
    private int size;
    /** 从 0 开始的页码 */
    private int number;
}
