package com.mg.platform.service;

import com.mg.platform.domain.Template;
import com.mg.platform.domain.TemplateVersion;
import com.mg.platform.repo.ActivityTemplateRepository;
import com.mg.platform.repo.TemplateRepository;
import com.mg.platform.repo.TemplateVersionRepository;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AdminService {
    // Phase 1: designerType 收口（创建入口统一校验与默认值）
    /** 新增类型占位：仅输入层合法化；Designer 生成/导出在后续 Phase 接入。 */
    public static final String NEW_DESIGNER_TYPE = "NEW_DESIGNER_TYPE";

    private static final String DEFAULT_DESIGNER_TYPE = "GENERIC_V1";

    private final TemplateRepository templateRepository;
    private final TemplateVersionRepository templateVersionRepository;
    private final ActivityTemplateRepository activityTemplateRepository;
    private final TemplateTypeRoutingService templateTypeRoutingService;

    public List<Template> getAllTemplates(boolean includeDeleted) {
        if (includeDeleted) {
            return templateRepository.findAll();
        } else {
            return templateRepository.findAllNotDeleted();
        }
    }

    public Template getTemplateById(Long id) {
        return templateRepository.findByIdNotDeleted(id)
                .orElseThrow(() -> new RuntimeException("Template not found"));
    }

    public Template createTemplate(CreateTemplateRequest request) {
        Template template = new Template();
        template.setCode(request.getCode());
        template.setName(request.getName());
        template.setDescription(request.getDescription());
        template.setType(request.getType());
        template.setDesignerType(resolveAndValidateDesignerType(request.getDesignerType()));
        template.setStatus("ACTIVE");
        template.setContentJson(request.getContentJson());
        template.setCoverUrl(request.getCoverUrl());
        return templateRepository.save(template);
    }

    /**
     * 统一处理 designerType：
     * 1) 缺省（null/空串/空白）=> 默认 GENERIC_V1（新增类型永远不会作为默认值）
     * 2) 非法值 => 明确抛错
     * 3) 收口到单点，避免散落在多个入口
     * <p>模板根属性 designerType 创建后固定：本服务无模板更新入口；版本更新请求也不携带 designerType。</p>
     */
    private String resolveAndValidateDesignerType(String designerType) {
        String normalized = designerType == null ? null : designerType.trim();
        if (normalized == null || normalized.isEmpty()) {
            templateTypeRoutingService.assertEnabledCodeForCreate(DEFAULT_DESIGNER_TYPE);
            return DEFAULT_DESIGNER_TYPE;
        }
        templateTypeRoutingService.assertEnabledCodeForCreate(normalized);
        return normalized;
    }

    public TemplateVersion createTemplateVersion(Long templateId, CreateVersionRequest request) {
        Template template = templateRepository.findByIdNotDeleted(templateId)
                .orElseThrow(() -> new RuntimeException("Template not found"));

        TemplateVersion version = new TemplateVersion();
        version.setTemplate(template);
        version.setVersion(request.getVersion());
        version.setPackageUrl(request.getPackageUrl());
        version.setPackageObjectKey(request.getPackageObjectKey());
        version.setChecksum(request.getChecksum());
        version.setManifestJson(request.getManifestJson());
        version.setStatus("ACTIVE");
        return templateVersionRepository.save(version);
    }

    public List<TemplateVersion> listTemplateVersions(Long templateId) {
        // 验证模板是否存在（不包括已删除的）
        templateRepository.findByIdNotDeleted(templateId)
                .orElseThrow(() -> new RuntimeException("Template not found"));
        
        // 返回该模板的所有版本，按 id 降序排列（最新的在前）
        return templateVersionRepository.findByTemplateIdOrderByIdDesc(templateId);
    }

    @Transactional
    public TemplateVersion updateTemplateVersion(Long templateId, Long versionId, UpdateVersionRequest request) {
        // 验证模板是否存在（不包括已删除的）
        templateRepository.findByIdNotDeleted(templateId)
                .orElseThrow(() -> new RuntimeException("Template not found"));
        
        // 获取版本
        TemplateVersion version = templateVersionRepository.findById(versionId)
                .orElseThrow(() -> new RuntimeException("Template version not found"));
        
        // 验证版本属于该模板
        if (!version.getTemplate().getId().equals(templateId)) {
            throw new RuntimeException("Template version does not belong to the specified template");
        }
        
        // 更新允许编辑的字段（version 不可编辑）
        if (request.getPackageUrl() != null) {
            version.setPackageUrl(request.getPackageUrl());
        }
        if (request.getPackageObjectKey() != null) {
            version.setPackageObjectKey(request.getPackageObjectKey());
        }
        if (request.getChecksum() != null) {
            version.setChecksum(request.getChecksum());
        }
        if (request.getManifestJson() != null) {
            version.setManifestJson(request.getManifestJson());
        }
        
        return templateVersionRepository.save(version);
    }

    @Transactional
    public void deleteTemplateVersion(Long templateId, Long versionId) {
        // 验证模板是否存在（不包括已删除的）
        templateRepository.findByIdNotDeleted(templateId)
                .orElseThrow(() -> new RuntimeException("Template not found"));
        
        // 获取版本
        TemplateVersion version = templateVersionRepository.findById(versionId)
                .orElseThrow(() -> new RuntimeException("Template version not found"));
        
        // 验证版本属于该模板
        if (!version.getTemplate().getId().equals(templateId)) {
            throw new RuntimeException("Template version does not belong to the specified template");
        }
        
        // 检查是否为 ACTIVE 状态
        if ("ACTIVE".equals(version.getStatus())) {
            throw new RuntimeException("Cannot delete ACTIVE version. Please set another version as ACTIVE first.");
        }
        
        // 检查是否被 activity_templates 引用
        if (activityTemplateRepository.existsByTemplateVersionId(versionId)) {
            long count = activityTemplateRepository.countByTemplateVersionId(versionId);
            throw new RuntimeException(
                String.format("Cannot delete template version because it is being used by %d activity(ies). " +
                    "Please remove it from all activities first.", count)
            );
        }
        
        // 物理删除
        templateVersionRepository.delete(version);
    }

    @Transactional
    public TemplateVersion activateTemplateVersion(Long templateId, Long versionId) {
        // 验证模板是否存在（不包括已删除的）
        templateRepository.findByIdNotDeleted(templateId)
                .orElseThrow(() -> new RuntimeException("Template not found"));
        
        // 获取版本
        TemplateVersion version = templateVersionRepository.findById(versionId)
                .orElseThrow(() -> new RuntimeException("Template version not found"));
        
        // 验证版本属于该模板
        if (!version.getTemplate().getId().equals(templateId)) {
            throw new RuntimeException("Template version does not belong to the specified template");
        }
        
        // 将该模板下所有版本设为 INACTIVE
        List<TemplateVersion> allVersions = templateVersionRepository.findByTemplateIdOrderByIdDesc(templateId);
        for (TemplateVersion v : allVersions) {
            v.setStatus("INACTIVE");
        }
        templateVersionRepository.saveAll(allVersions);
        
        // 将目标版本设为 ACTIVE
        version.setStatus("ACTIVE");
        return templateVersionRepository.save(version);
    }

    @Data
    public static class CreateTemplateRequest {
        private String code;
        private String name;
        private String description;
        private String type;
        private String designerType;
        private String contentJson;
        private String coverUrl;
    }

    @Data
    public static class CreateVersionRequest {
        private String version;
        private String packageUrl;
        private String packageObjectKey;
        private String checksum;
        private String manifestJson;
    }

    @Transactional
    public void deleteTemplate(Long id) {
        Template template = templateRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Template not found"));
        
        // 如果已经删除，幂等返回
        if (template.getDeletedAt() != null) {
            return;
        }
        
        // 软删除：设置 deletedAt
        template.setDeletedAt(LocalDateTime.now());
        templateRepository.save(template);
    }

    @Transactional
    public void restoreTemplate(Long id) {
        Template template = templateRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Template not found"));
        
        // 如果未删除，直接返回
        if (template.getDeletedAt() == null) {
            return;
        }
        
        // 恢复：清除 deletedAt
        template.setDeletedAt(null);
        templateRepository.save(template);
    }

    @Data
    public static class UpdateVersionRequest {
        private String packageUrl;
        private String packageObjectKey;
        private String checksum;
        private String manifestJson;
    }
}
