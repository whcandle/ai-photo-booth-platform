package com.mg.platform.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;
import java.nio.file.Paths;

@Configuration
public class DesignerStorageResourceConfig implements WebMvcConfigurer {

    @Value("${designer.storage.base-path:./storage/designer}")
    private String storageBasePath;

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        Path absoluteBasePath = Paths.get(storageBasePath).toAbsolutePath().normalize();
        String location = absoluteBasePath.toUri().toString();
        registry.addResourceHandler("/storage/designer/**")
                .addResourceLocations(location);
    }
}
