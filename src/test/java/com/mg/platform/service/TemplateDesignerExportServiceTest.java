package com.mg.platform.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mg.platform.service.designer.type.IdPhotoTemplateTypeStrategy;
import com.mg.platform.service.designer.type.StylePortraitTemplateTypeStrategy;
import com.mg.platform.service.designer.type.TemplateTypeRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * 回归：导出 ZIP 内 rules 等与策略化前一致（含 NEW 与 STYLE 共用策略路径）。
 */
@ExtendWith(MockitoExtension.class)
class TemplateDesignerExportServiceTest {

    @Mock
    private DraftAssetsResolver draftAssetsResolver;
    @Mock
    private TemplateTypeRoutingService templateTypeRoutingService;

    private TemplateDesignerExportService exportService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        TemplateTypeRegistry registry = new TemplateTypeRegistry();
        registry.register("ID_PHOTO_V1", new IdPhotoTemplateTypeStrategy());
        StylePortraitTemplateTypeStrategy style = new StylePortraitTemplateTypeStrategy();
        registry.register("STYLE_PORTRAIT_V1", style);
        registry.register(AdminService.NEW_DESIGNER_TYPE, style);
        when(templateTypeRoutingService.resolveRegistryKey(anyString())).thenAnswer(inv -> {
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
        exportService = new TemplateDesignerExportService(draftAssetsResolver, templateTypeRoutingService, registry);
    }

    @Test
    void testExportZip_IdPhotoV1_Success() throws Exception {
        byte[] baseZip = buildBaseZip();
        String editorStateJson = "{\"formState\":{\"segmentation\":{\"enabled\":true,\"timeoutMs\":7000}}}";

        byte[] out = exportService.exportZip(
                "ID_PHOTO_V1",
                "tpl_a",
                "1.0.0",
                baseZip,
                editorStateJson
        );

        JsonNode rules = objectMapper.readTree(readZipEntryAsString(out, "rules.json"));
        assertEquals("C_CUTOUT_COMPOSE", rules.get("pipelineMode").asText());
        assertEquals(7000, rules.get("segmentation").get("timeoutMs").asInt());
    }

    @Test
    void testExportZip_StylePortraitV1_Success() throws Exception {
        when(draftAssetsResolver.resolve(anyString())).thenReturn("img".getBytes(StandardCharsets.UTF_8));

        byte[] baseZip = buildBaseZip();
        String editorStateJson = "{\"formState\":{\"ai\":{\"variants\":[{\"name\":\"v1\",\"prompt\":\"p1\",\"styleImage\":\"draftAsset://1\"}]}}}";

        byte[] out = exportService.exportZip(
                "STYLE_PORTRAIT_V1",
                "tpl_b",
                "1.0.0",
                baseZip,
                editorStateJson
        );

        JsonNode rules = objectMapper.readTree(readZipEntryAsString(out, "rules.json"));
        assertEquals("B_IMG2IMG", rules.get("pipelineMode").asText());
        assertTrue(rules.get("ai").get("variants").isArray());
    }

    @Test
    void testExportZip_NewDesignerType_ReusesStylePortraitExport() throws Exception {
        when(draftAssetsResolver.resolve(anyString())).thenReturn("img".getBytes(StandardCharsets.UTF_8));

        byte[] baseZip = buildBaseZip();
        String editorStateJson = "{\"formState\":{\"ai\":{\"variants\":[{\"name\":\"v1\",\"prompt\":\"p1\",\"styleImage\":\"draftAsset://1\"}]}}}";

        byte[] out = exportService.exportZip(
                AdminService.NEW_DESIGNER_TYPE,
                "tpl_new",
                "1.0.0",
                baseZip,
                editorStateJson
        );

        JsonNode rules = objectMapper.readTree(readZipEntryAsString(out, "rules.json"));
        assertEquals("B_IMG2IMG", rules.get("pipelineMode").asText());
        assertTrue(rules.get("ai").get("variants").isArray());
    }

    /** Phase 5：导出与运行时一致 — NEW_DESIGNER_TYPE 与 STYLE_PORTRAIT_V1 在同输入下 rules.json 等价。 */
    @Test
    void testExportZip_NewDesignerType_RulesJsonEqualsStylePortraitExport() throws Exception {
        when(draftAssetsResolver.resolve(anyString())).thenReturn("img".getBytes(StandardCharsets.UTF_8));

        byte[] baseZip = buildBaseZip();
        String editorStateJson =
                "{\"formState\":{\"ai\":{\"variants\":[{\"name\":\"v1\",\"prompt\":\"p1\",\"styleImage\":\"draftAsset://1\"}]}}}";

        byte[] styleZip = exportService.exportZip(
                "STYLE_PORTRAIT_V1",
                "tpl_cmp_style",
                "1.0.0",
                baseZip,
                editorStateJson
        );
        byte[] newZip = exportService.exportZip(
                AdminService.NEW_DESIGNER_TYPE,
                "tpl_cmp_new",
                "1.0.0",
                baseZip,
                editorStateJson
        );

        JsonNode rulesStyle = objectMapper.readTree(readZipEntryAsString(styleZip, "rules.json"));
        JsonNode rulesNew = objectMapper.readTree(readZipEntryAsString(newZip, "rules.json"));
        assertEquals(rulesStyle, rulesNew);
    }

    @Test
    void testExportZip_UnsupportedDesignerType_FailsFast() {
        byte[] baseZip = assertDoesNotThrow(this::buildBaseZip);
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                exportService.exportZip("GENERIC_V1", "tpl_x", "1.0.0", baseZip, "{}")
        );
        assertTrue(ex.getMessage().contains("Unsupported designerType"));
    }

    private byte[] buildBaseZip() throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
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

    private String readZipEntryAsString(byte[] zipBytes, String targetEntry) throws IOException {
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(zipBytes))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                if (targetEntry.equals(entry.getName())) {
                    return new String(zis.readAllBytes(), StandardCharsets.UTF_8);
                }
                zis.closeEntry();
            }
        }
        throw new IllegalStateException("Entry not found: " + targetEntry);
    }
}
