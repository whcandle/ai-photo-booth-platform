package com.mg.platform.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mg.platform.domain.Template;
import com.mg.platform.domain.TemplateDraft;
import com.mg.platform.service.designer.type.IdPhotoTemplateTypeStrategy;
import com.mg.platform.service.designer.type.StylePortraitTemplateTypeStrategy;
import com.mg.platform.service.designer.type.TemplateTypeRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 策略化回归：对每种已注册 designerType 串联
 * {@link TemplateDesignerService} 运行时生成与 {@link TemplateDesignerExportService} 导出，
 * 与 {@link AdminService#createTemplate}、活动绑定/设备拉取链路分别在其它用例覆盖。
 * <p>步骤 6：发布/导出/运行时 ID、STYLE、NEW 行为与策略化前一致（本类闭环断言）。</p>
 */
class DesignerTypeStrategyRegressionTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    private TemplateTypeRegistry buildRegistry(DraftAssetsResolver draftAssetsResolver) {
        TemplateTypeRegistry registry = new TemplateTypeRegistry();
        registry.register("ID_PHOTO_V1", new IdPhotoTemplateTypeStrategy());
        StylePortraitTemplateTypeStrategy style = new StylePortraitTemplateTypeStrategy();
        registry.register("STYLE_PORTRAIT_V1", style);
        registry.register(AdminService.NEW_DESIGNER_TYPE, style);
        return registry;
    }

    private static TemplateTypeRoutingService routingMockMatchingDictionary() {
        TemplateTypeRoutingService routing = mock(TemplateTypeRoutingService.class);
        when(routing.resolveRegistryKey(anyString())).thenAnswer(inv -> {
            String c = inv.getArgument(0, String.class);
            if (c == null) {
                throw new IllegalArgumentException("Unsupported designerType in runtime/export flow: null");
            }
            String t = c.trim();
            if ("GENERIC_V1".equals(t)) {
                throw new IllegalArgumentException("Unsupported designerType in runtime/export flow: GENERIC_V1");
            }
            if (AdminService.NEW_DESIGNER_TYPE.equals(t)) {
                return "STYLE_PORTRAIT_V1";
            }
            return t;
        });
        return routing;
    }

    private TemplateDesignerService buildDesignerService(TemplateTypeRegistry registry, DraftAssetsResolver dar) {
        TemplateTypeRoutingService routing = routingMockMatchingDictionary();
        TemplateDesignerExportService export = new TemplateDesignerExportService(dar, routing, registry);
        return new TemplateDesignerService(
                mock(com.mg.platform.repo.TemplateDraftRepository.class),
                mock(com.mg.platform.repo.TemplateDraftAssetRepository.class),
                mock(com.mg.platform.repo.TemplateBuildRepository.class),
                mock(com.mg.platform.repo.TemplateRepository.class),
                mock(com.mg.platform.repo.TemplateVersionRepository.class),
                mock(AdminService.class),
                mock(com.mg.platform.storage.ObjectStorageService.class),
                mock(org.springframework.web.client.RestTemplate.class),
                export,
                routing,
                registry
        );
    }

    private byte[] minimalBaseZip() throws Exception {
        java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(baos)) {
            Map<String, String> entries = new HashMap<>();
            entries.put("manifest.json", "{\"manifestVersion\":1}");
            entries.put("rules.json", "{}");
            entries.put("flow.json", "{\"version\":1,\"steps\":[]}");
            for (Map.Entry<String, String> e : entries.entrySet()) {
                zos.putNextEntry(new ZipEntry(e.getKey()));
                zos.write(e.getValue().getBytes(StandardCharsets.UTF_8));
                zos.closeEntry();
            }
        }
        return baos.toByteArray();
    }

    @Test
    void closedLoop_IdPhotoV1_RuntimeAndExport() throws Exception {
        DraftAssetsResolver dar = mock(DraftAssetsResolver.class);
        TemplateTypeRegistry registry = buildRegistry(dar);
        TemplateDesignerService designerService = buildDesignerService(registry, dar);

        TemplateDraft draft = draft("ID_PHOTO_V1", "{\"formState\":{\"segmentation\":{\"enabled\":true}}}");
        Path tempDir = Files.createTempDirectory("reg_id_");
        try {
            ReflectionTestUtils.invokeMethod(designerService, "generateRuntimeFilesForDraft", draft, tempDir, "1.0.0");
            JsonNode runtimeRules = objectMapper.readTree(Files.readString(tempDir.resolve("rules.json")));
            assertEquals("C_CUTOUT_COMPOSE", runtimeRules.get("pipelineMode").asText());
        } finally {
            cleanupTemp(tempDir);
        }

        TemplateDesignerExportService exportService = new TemplateDesignerExportService(dar, routingMockMatchingDictionary(), registry);
        byte[] zip = exportService.exportZip(
                "ID_PHOTO_V1", "tpl", "1.0.0", minimalBaseZip(),
                "{\"formState\":{\"segmentation\":{\"enabled\":true}}}");
        JsonNode exportRules = objectMapper.readTree(readZipEntry(zip, "rules.json"));
        assertEquals("C_CUTOUT_COMPOSE", exportRules.get("pipelineMode").asText());
    }

    @Test
    void closedLoop_StylePortraitV1_RuntimeAndExport() throws Exception {
        DraftAssetsResolver dar = mock(DraftAssetsResolver.class);
        when(dar.resolve(anyString())).thenReturn("x".getBytes(StandardCharsets.UTF_8));
        TemplateTypeRegistry registry = buildRegistry(dar);
        TemplateDesignerService designerService = buildDesignerService(registry, dar);

        TemplateDraft draft = draft("STYLE_PORTRAIT_V1", "{\"formState\":{\"ai\":{\"variants\":[]}}}");
        Path tempDir = Files.createTempDirectory("reg_style_");
        try {
            ReflectionTestUtils.invokeMethod(designerService, "generateRuntimeFilesForDraft", draft, tempDir, "1.0.0");
            JsonNode runtimeRules = objectMapper.readTree(Files.readString(tempDir.resolve("rules.json")));
            assertEquals("B_IMG2IMG", runtimeRules.get("pipelineMode").asText());
        } finally {
            cleanupTemp(tempDir);
        }

        TemplateDesignerExportService exportService = new TemplateDesignerExportService(dar, routingMockMatchingDictionary(), registry);
        byte[] zip = exportService.exportZip(
                "STYLE_PORTRAIT_V1", "tpl", "1.0.0", minimalBaseZip(),
                "{\"formState\":{\"ai\":{\"variants\":[{\"name\":\"v1\",\"prompt\":\"p\",\"styleImage\":\"draftAsset://1\"}]}}}");
        JsonNode exportRules = objectMapper.readTree(readZipEntry(zip, "rules.json"));
        assertEquals("B_IMG2IMG", exportRules.get("pipelineMode").asText());
    }

    @Test
    void closedLoop_NewDesignerType_RuntimeAndExport() throws Exception {
        DraftAssetsResolver dar = mock(DraftAssetsResolver.class);
        when(dar.resolve(anyString())).thenReturn("x".getBytes(StandardCharsets.UTF_8));
        TemplateTypeRegistry registry = buildRegistry(dar);
        TemplateDesignerService designerService = buildDesignerService(registry, dar);

        TemplateDraft draft = draft(AdminService.NEW_DESIGNER_TYPE, "{\"formState\":{\"ai\":{\"variants\":[]}}}");
        Path tempDir = Files.createTempDirectory("reg_new_");
        try {
            ReflectionTestUtils.invokeMethod(designerService, "generateRuntimeFilesForDraft", draft, tempDir, "1.0.0");
            JsonNode runtimeRules = objectMapper.readTree(Files.readString(tempDir.resolve("rules.json")));
            assertEquals("B_IMG2IMG", runtimeRules.get("pipelineMode").asText());
        } finally {
            cleanupTemp(tempDir);
        }

        TemplateDesignerExportService exportService = new TemplateDesignerExportService(dar, routingMockMatchingDictionary(), registry);
        byte[] zip = exportService.exportZip(
                AdminService.NEW_DESIGNER_TYPE, "tpl", "1.0.0", minimalBaseZip(),
                "{\"formState\":{\"ai\":{\"variants\":[{\"name\":\"v1\",\"prompt\":\"p\",\"styleImage\":\"draftAsset://1\"}]}}}");
        JsonNode exportRules = objectMapper.readTree(readZipEntry(zip, "rules.json"));
        assertEquals("B_IMG2IMG", exportRules.get("pipelineMode").asText());
    }

    private TemplateDraft draft(String designerType, String editorStateJson) {
        Template template = new Template();
        template.setId(1L);
        template.setCode("tpl");
        template.setDesignerType(designerType);
        template.setStatus("ACTIVE");
        TemplateDraft d = new TemplateDraft();
        d.setTemplate(template);
        d.setEditorStateJson(editorStateJson);
        return d;
    }

    private void cleanupTemp(Path tempDir) throws Exception {
        Files.deleteIfExists(tempDir.resolve("manifest.json"));
        Files.deleteIfExists(tempDir.resolve("rules.json"));
        Files.deleteIfExists(tempDir.resolve("flow.json"));
        Files.deleteIfExists(tempDir);
    }

    private String readZipEntry(byte[] zipBytes, String name) throws Exception {
        try (java.util.zip.ZipInputStream zis = new java.util.zip.ZipInputStream(new java.io.ByteArrayInputStream(zipBytes))) {
            java.util.zip.ZipEntry e;
            while ((e = zis.getNextEntry()) != null) {
                if (name.equals(e.getName())) {
                    return new String(zis.readAllBytes(), StandardCharsets.UTF_8);
                }
                zis.closeEntry();
            }
        }
        throw new IllegalStateException("missing " + name);
    }
}
