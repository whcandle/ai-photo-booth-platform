package com.mg.platform.service.designer.type;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 注册表：designerType → {@link TemplateTypeStrategy}。
 * <p>NEW_DESIGNER_TYPE 与 STYLE_PORTRAIT_V1 注册同一策略实例。</p>
 */
public final class TemplateTypeRegistry {

    private final Map<String, TemplateTypeStrategy> strategies = new LinkedHashMap<>();

    public void register(String designerTypeKey, TemplateTypeStrategy strategy) {
        strategies.put(designerTypeKey, strategy);
    }

    public TemplateTypeStrategy resolve(String designerType) {
        if (designerType == null) {
            throw new IllegalArgumentException(
                    "Unsupported designerType in runtime/export flow: null"
                            + ". Supported values: " + String.join(", ", registeredKeys())
            );
        }
        String normalized = designerType.trim();
        TemplateTypeStrategy strategy = strategies.get(normalized);
        if (strategy == null) {
            throw new IllegalArgumentException(
                    "Unsupported designerType in runtime/export flow: " + normalized
                            + ". Supported values: " + String.join(", ", registeredKeys())
            );
        }
        return strategy;
    }

    public Set<String> registeredKeys() {
        return strategies.keySet().stream().collect(Collectors.toCollection(java.util.LinkedHashSet::new));
    }

    /** 用于异常文案：稳定顺序 */
    public String supportedValuesDisplay() {
        return String.join(", ", registeredKeys());
    }

    /** 测试：STYLE 与 NEW 是否同一实例 */
    public boolean sameStrategyInstance(String keyA, String keyB) {
        return strategies.get(keyA) == strategies.get(keyB);
    }
}
