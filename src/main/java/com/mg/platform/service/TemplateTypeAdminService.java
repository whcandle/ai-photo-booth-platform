package com.mg.platform.service;

import com.mg.platform.domain.TemplateType;
import com.mg.platform.repo.TemplateTypeRepository;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 运营字典 CRUD：{@code template_types}。更新请求<strong>不允许修改</strong> {@code code}。
 */
@Service
@RequiredArgsConstructor
public class TemplateTypeAdminService {

    private final TemplateTypeRepository templateTypeRepository;

    public List<TemplateType> listNotDeleted() {
        return templateTypeRepository.findAllByDeletedAtIsNullOrderBySortOrderAscCodeAsc();
    }

    /**
     * @param enabledOnly when {@code true}, only enabled and not deleted; when {@code null/false}, all not deleted
     */
    public List<TemplateType> listNotDeleted(Boolean enabledOnly) {
        List<TemplateType> all = listNotDeleted();
        if (Boolean.TRUE.equals(enabledOnly)) {
            return all.stream().filter(TemplateType::isEnabled).toList();
        }
        return all;
    }

    public TemplateType getById(Long id) {
        return templateTypeRepository.findById(id)
                .filter(t -> t.getDeletedAt() == null)
                .orElseThrow(() -> new RuntimeException("Template type not found"));
    }

    @Transactional
    public TemplateType create(CreateTemplateTypeRequest request) {
        String code = request.getCode() == null ? null : request.getCode().trim();
        if (code == null || code.isEmpty()) {
            throw new RuntimeException("code is required");
        }
        if (templateTypeRepository.existsByCodeAndDeletedAtIsNull(code)) {
            throw new RuntimeException("Template type code already exists: " + code);
        }
        TemplateType t = new TemplateType();
        t.setCode(code);
        t.setName(request.getName() == null ? "" : request.getName().trim());
        t.setDescription(request.getDescription());
        t.setStrategyKey(request.getStrategyKey());
        t.setDesignerSchemaKey(request.getDesignerSchemaKey());
        t.setEnabled(request.isEnabled());
        t.setSortOrder(request.getSortOrder());
        return templateTypeRepository.save(t);
    }

    /**
     * 更新展示字段与策略元数据；{@code code} 不可通过本接口修改（请求体不含 code）。
     */
    @Transactional
    public TemplateType update(Long id, UpdateTemplateTypeRequest request) {
        TemplateType t = getById(id);
        if (request.getName() != null) {
            t.setName(request.getName().trim());
        }
        if (request.getDescription() != null) {
            t.setDescription(request.getDescription());
        }
        if (request.getStrategyKey() != null) {
            t.setStrategyKey(request.getStrategyKey().isBlank() ? null : request.getStrategyKey().trim());
        }
        if (request.getDesignerSchemaKey() != null) {
            t.setDesignerSchemaKey(
                    request.getDesignerSchemaKey().isBlank() ? null : request.getDesignerSchemaKey().trim());
        }
        if (request.getSortOrder() != null) {
            t.setSortOrder(request.getSortOrder());
        }
        if (request.getEnabled() != null) {
            t.setEnabled(request.getEnabled());
        }
        return templateTypeRepository.save(t);
    }

    @Transactional
    public TemplateType setEnabled(Long id, boolean enabled) {
        TemplateType t = getById(id);
        t.setEnabled(enabled);
        return templateTypeRepository.save(t);
    }

    @Transactional
    public void softDelete(Long id) {
        TemplateType t = getById(id);
        t.setDeletedAt(LocalDateTime.now());
        templateTypeRepository.save(t);
    }

    @Data
    public static class CreateTemplateTypeRequest {
        private String code;
        private String name;
        private String description;
        private String strategyKey;
        private String designerSchemaKey;
        private boolean enabled = true;
        private int sortOrder;
    }

    @Data
    public static class UpdateTemplateTypeRequest {
        private String name;
        private String description;
        private String strategyKey;
        private String designerSchemaKey;
        private Integer sortOrder;
        private Boolean enabled;
    }
}
