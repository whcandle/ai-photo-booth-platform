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
    void testExportZip_IdPhotoV1_BackgroundUpload_RewritesBgAndManifestBackground() throws Exception {
        when(draftAssetsResolver.resolve(anyString())).thenReturn("bg-bytes".getBytes(StandardCharsets.UTF_8));

        byte[] baseZip = buildBaseZip();
        String editorStateJson =
                "{\"formState\":{\"background\":{\"ref\":\"/storage/designer/assets/167/bg_upload.jpg\",\"ext\":\"jpg\",\"filename\":\"bg.jpg\"}}}";

        byte[] out = exportService.exportZip(
                "ID_PHOTO_V1",
                "tpl_bg",
                "1.0.0",
                baseZip,
                editorStateJson
        );

        JsonNode manifest = objectMapper.readTree(readZipEntryAsString(out, "manifest.json"));
        assertEquals("bg.jpg", manifest.get("compose").get("background").asText());
        assertEquals("bg-bytes", readZipEntryAsString(out, "assets/bg.jpg"));
    }

    @Test
    void testExportZip_IdPhotoV1_WithoutUploadedBackground_KeepsDefaultManifestBackground() throws Exception {
        byte[] baseZip = buildBaseZip();
        String editorStateJson = "{\"formState\":{\"segmentation\":{\"enabled\":true}}}";

        byte[] out = exportService.exportZip(
                "ID_PHOTO_V1",
                "tpl_default_bg",
                "1.0.0",
                baseZip,
                editorStateJson
        );

        JsonNode manifest = objectMapper.readTree(readZipEntryAsString(out, "manifest.json"));
        assertEquals("bg.png", manifest.get("compose").get("background").asText());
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

    @Test
    void testExportZip_IdPhotoV1_PatchesOutputAndPrimaryPhotoFromFormState() throws Exception {
        byte[] baseZip = buildIdPhotoRichBaseZip();
        String editorStateJson = "{"
                + "\"formState\":{"
                + "\"segmentation\":{\"enabled\":true,\"timeoutMs\":5000},"
                + "\"output\":{\"width\":640,\"height\":480,\"format\":\"png\"},"
                + "\"compose\":{\"photos\":[{\"id\":\"p1\",\"source\":\"cutout\",\"x\":12,\"y\":34,\"w\":500,\"h\":400,\"fit\":\"contain\",\"z\":7}]}"
                + "}"
                + "}";

        byte[] out = exportService.exportZip(
                "ID_PHOTO_V1",
                "tpl_idphoto_patch",
                "2.0.0",
                baseZip,
                editorStateJson
        );

        JsonNode manifest = objectMapper.readTree(readZipEntryAsString(out, "manifest.json"));
        assertEquals(640, manifest.get("output").get("width").asInt());
        assertEquals(480, manifest.get("output").get("height").asInt());
        assertEquals("png", manifest.get("output").get("format").asText());
        JsonNode p0 = manifest.get("compose").get("photos").get(0);
        assertEquals("p1", p0.get("id").asText());
        assertEquals("cutout", p0.get("source").asText());
        assertEquals(12, p0.get("x").asInt());
        assertEquals(34, p0.get("y").asInt());
        assertEquals(500, p0.get("w").asInt());
        assertEquals(400, p0.get("h").asInt());
        assertEquals("contain", p0.get("fit").asText());
        assertEquals(7, p0.get("z").asInt());
        JsonNode rules = objectMapper.readTree(readZipEntryAsString(out, "rules.json"));
        assertEquals(5000, rules.get("segmentation").get("timeoutMs").asInt());
    }

    @Test
    void testExportZip_IdPhotoV1_UsesBaselineOutputWhenFormOmitsOutput() throws Exception {
        byte[] baseZip = buildIdPhotoRichBaseZip();
        String editorStateJson = "{\"formState\":{\"segmentation\":{\"enabled\":true}}}";

        byte[] out = exportService.exportZip(
                "ID_PHOTO_V1",
                "tpl_idphoto_baseline_out",
                "1.5.0",
                baseZip,
                editorStateJson
        );

        JsonNode manifest = objectMapper.readTree(readZipEntryAsString(out, "manifest.json"));
        assertEquals(800, manifest.get("output").get("width").asInt());
        assertEquals(1200, manifest.get("output").get("height").asInt());
        assertEquals("jpeg", manifest.get("output").get("format").asText());
        JsonNode p0 = manifest.get("compose").get("photos").get(0);
        assertEquals("slot_b", p0.get("id").asText());
        assertEquals(5, p0.get("x").asInt());
    }

    @Test
    void testExportZip_IdPhotoV1_SameInputTwice_ManifestJsonIdentical() throws Exception {
        byte[] baseZip = buildIdPhotoRichBaseZip();
        String editorStateJson =
                "{\"formState\":{\"output\":{\"width\":300,\"height\":200},\"compose\":{\"photos\":[{\"x\":1,\"y\":2,\"w\":50,\"h\":60,\"fit\":\"cover\"}]}}}";

        byte[] a = exportService.exportZip("ID_PHOTO_V1", "t1", "1.0.0", baseZip, editorStateJson);
        byte[] b = exportService.exportZip("ID_PHOTO_V1", "t2", "9.9.9", baseZip, editorStateJson);

        JsonNode ma = objectMapper.readTree(readZipEntryAsString(a, "manifest.json"));
        JsonNode mb = objectMapper.readTree(readZipEntryAsString(b, "manifest.json"));
        assertEquals(ma.get("output"), mb.get("output"));
        assertEquals(ma.get("compose").get("photos").get(0), mb.get("compose").get("photos").get(0));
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

    /** 基线 manifest 含 output 与 compose.photos[0]，用于验证 export 合并与 formState 覆盖。 */
    private byte[] buildIdPhotoRichBaseZip() throws IOException {
        String manifest = "{"
                + "\"manifestVersion\":1,"
                + "\"output\":{\"width\":800,\"height\":1200,\"format\":\"jpeg\"},"
                + "\"compose\":{\"background\":\"bg.png\",\"photos\":["
                + "{\"id\":\"slot_b\",\"source\":\"raw\",\"x\":5,\"y\":6,\"w\":700,\"h\":900,\"fit\":\"contain\",\"z\":2}"
                + "]}"
                + "}";
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(baos)) {
            Map<String, String> entries = new HashMap<>();
            entries.put("manifest.json", manifest);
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
