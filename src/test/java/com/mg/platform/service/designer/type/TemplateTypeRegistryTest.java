package com.mg.platform.service.designer.type;

import com.mg.platform.service.AdminService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 策略化后：注册表包含全部现有 designerType，STYLE 与 NEW 共用同一策略实例。
 */
class TemplateTypeRegistryTest {

    private TemplateTypeRegistry registry;

    @BeforeEach
    void setUp() {
        registry = new TemplateTypeRegistry();
        registry.register("ID_PHOTO_V1", new IdPhotoTemplateTypeStrategy());
        StylePortraitTemplateTypeStrategy style = new StylePortraitTemplateTypeStrategy();
        registry.register("STYLE_PORTRAIT_V1", style);
        registry.register(AdminService.NEW_DESIGNER_TYPE, style);
    }

    @Test
    void resolve_StylePortraitAndNewDesignerType_SameInstance() {
        assertTrue(registry.sameStrategyInstance("STYLE_PORTRAIT_V1", AdminService.NEW_DESIGNER_TYPE));
        assertNotSame(
                registry.resolve("ID_PHOTO_V1"),
                registry.resolve("STYLE_PORTRAIT_V1")
        );
    }

    @Test
    void resolve_UnknownType_Throws() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                registry.resolve("GENERIC_V1"));
        assertTrue(ex.getMessage().contains("Unsupported designerType"));
    }

    @Test
    void resolve_Null_Throws() {
        assertThrows(IllegalArgumentException.class, () -> registry.resolve(null));
    }
}
