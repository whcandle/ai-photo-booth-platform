package com.mg.platform.service.designer.config;

import com.mg.platform.service.AdminService;
import com.mg.platform.service.designer.type.IdPhotoTemplateTypeStrategy;
import com.mg.platform.service.designer.type.StylePortraitTemplateTypeStrategy;
import com.mg.platform.service.designer.type.TemplateTypeRegistry;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class DesignerTemplateTypeConfiguration {

    @Bean
    public TemplateTypeRegistry templateTypeRegistry(
            IdPhotoTemplateTypeStrategy idPhotoTemplateTypeStrategy,
            StylePortraitTemplateTypeStrategy stylePortraitTemplateTypeStrategy
    ) {
        TemplateTypeRegistry registry = new TemplateTypeRegistry();
        registry.register("ID_PHOTO_V1", idPhotoTemplateTypeStrategy);
        registry.register("STYLE_PORTRAIT_V1", stylePortraitTemplateTypeStrategy);
        registry.register(AdminService.NEW_DESIGNER_TYPE, stylePortraitTemplateTypeStrategy);
        return registry;
    }
}
