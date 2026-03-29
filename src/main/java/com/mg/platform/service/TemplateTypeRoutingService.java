package com.mg.platform.service;

import com.mg.platform.domain.TemplateType;
import com.mg.platform.repo.TemplateTypeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * designerType 字典元数据：创建时校验 enabled code；运行时/导出将模板上的 code 解析为 Registry 的 strategy_key。
 * <p>策略实例仍由 {@link com.mg.platform.service.designer.type.TemplateTypeRegistry}（Spring 注册）提供。</p>
 */
@Service
@RequiredArgsConstructor
public class TemplateTypeRoutingService {

    private final TemplateTypeRepository templateTypeRepository;

    /**
     * 创建模板：code 必须存在、未软删、且 enabled=true。异常风格与 {@link AdminService} 现网一致（RuntimeException）。
     */
    public void assertEnabledCodeForCreate(String normalizedCode) {
        TemplateType row = templateTypeRepository.findByCodeAndNotDeleted(normalizedCode).orElse(null);
        List<String> allowed = templateTypeRepository.findEnabledCodesOrdered();
        if (row == null || !row.isEnabled()) {
            throw new RuntimeException(
                    "Invalid designerType: " + normalizedCode
                            + ". Allowed values: " + String.join(", ", allowed)
            );
        }
    }

    /**
     * Designer 运行时 / 导出：按模板上的 designerType（code）查字典，得到 Registry 键。
     * <p>仅要求未软删；disabled 的历史模板仍可解析，避免运营禁用类型后阻断已存在草稿/发布。</p>
     *
     * @throws IllegalArgumentException 与 {@link com.mg.platform.service.designer.type.TemplateTypeRegistry#resolve} 一致场景
     */
    public String resolveRegistryKey(String designerTypeCode) {
        if (designerTypeCode == null) {
            throw new IllegalArgumentException("Unsupported designerType in runtime/export flow: null");
        }
        String normalized = designerTypeCode.trim();
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("Unsupported designerType in runtime/export flow: ");
        }
        TemplateType row = templateTypeRepository.findByCodeAndNotDeleted(normalized).orElse(null);
        if (row == null) {
            throw new IllegalArgumentException(
                    "Unsupported designerType in runtime/export flow: " + normalized
            );
        }
        String key = row.getStrategyKey();
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException(
                    "Unsupported designerType in runtime/export flow: " + normalized
            );
        }
        return key.trim();
    }
}
