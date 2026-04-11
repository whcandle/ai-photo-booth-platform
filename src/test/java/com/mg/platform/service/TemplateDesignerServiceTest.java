package com.mg.platform.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mg.platform.domain.Template;
import com.mg.platform.domain.TemplateBuild;
import com.mg.platform.domain.TemplateDraft;
import com.mg.platform.domain.TemplateVersion;
import com.mg.platform.repo.TemplateBuildRepository;
import com.mg.platform.repo.TemplateDraftAssetRepository;
import com.mg.platform.repo.TemplateDraftRepository;
import com.mg.platform.repo.TemplateRepository;
import com.mg.platform.repo.TemplateVersionRepository;
import com.mg.platform.storage.ObjectStorageService;
import com.mg.platform.service.designer.type.IdPhotoTemplateTypeStrategy;
import com.mg.platform.service.designer.type.StylePortraitTemplateTypeStrategy;
import com.mg.platform.service.designer.type.TemplateTypeRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestTemplate;

import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Optional;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 回归：运行时生成 rules/manifest/flow 的分支与策略化前一致（ID_PHOTO / STYLE_PORTRAIT / NEW_DESIGNER_TYPE）。
 */
@ExtendWith(MockitoExtension.class)
class TemplateDesignerServiceTest {

    @Test
    void rewriteDesignerAssetPathsInJson_replacesDraftIdInUrl() {
        String in = "{\"styleImage\":\"/storage/designer/assets/5/foo.png\"}";
        String out = TemplateDesignerService.rewriteDesignerAssetPathsInJson(in, 5L, 99L);
        assertTrue(out.contains("/storage/designer/assets/99/"));
        assertFalse(out.contains("/storage/designer/assets/5/"));
    }

    @Mock
    private TemplateDraftRepository draftRepository;
    @Mock
    private TemplateDraftAssetRepository assetRepository;
    @Mock
    private TemplateBuildRepository buildRepository;
    @Mock
    private TemplateRepository templateRepository;
    @Mock
    private TemplateVersionRepository versionRepository;
    @Mock
    private AdminService adminService;
    @Mock
    private ObjectStorageService objectStorageService;
    @Mock
    private RestTemplate restTemplate;

    private TemplateDesignerExportService exportService;
    private TemplateDesignerService designerService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private static TemplateTypeRoutingService routingMockMatchingDictionary() {
        TemplateTypeRoutingService routing = Mockito.mock(TemplateTypeRoutingService.class);
        Mockito.lenient().when(routing.resolveRegistryKey(anyString())).thenAnswer(inv -> {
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

    @BeforeEach
    void setUp() {
        TemplateTypeRegistry registry = new TemplateTypeRegistry();
        registry.register("ID_PHOTO_V1", new IdPhotoTemplateTypeStrategy());
        StylePortraitTemplateTypeStrategy style = new StylePortraitTemplateTypeStrategy();
        registry.register("STYLE_PORTRAIT_V1", style);
        registry.register(AdminService.NEW_DESIGNER_TYPE, style);

        TemplateTypeRoutingService routing = routingMockMatchingDictionary();

        exportService = new TemplateDesignerExportService(
                Mockito.mock(DraftAssetsResolver.class),
                routing,
                registry
        );

        designerService = new TemplateDesignerService(
                draftRepository,
                assetRepository,
                buildRepository,
                templateRepository,
                versionRepository,
                adminService,
                objectStorageService,
                restTemplate,
                exportService,
                routing,
                registry
        );
        ReflectionTestUtils.setField(designerService, "storageBasePath", "./storage/designer-test");
    }

    @Test
    void testGenerateRuntimeFilesForDraft_IdPhotoV1() throws Exception {
        TemplateDraft draft = buildDraft("ID_PHOTO_V1", "{\"formState\":{\"segmentation\":{\"enabled\":true}}}");
        Path tempDir = Files.createTempDirectory("designer_runtime_id_");
        try {
            ReflectionTestUtils.invokeMethod(designerService, "generateRuntimeFilesForDraft", draft, tempDir, "1.0.0");
            JsonNode rules = objectMapper.readTree(Files.readString(tempDir.resolve("rules.json")));
            assertEquals("C_CUTOUT_COMPOSE", rules.get("pipelineMode").asText());
        } finally {
            Files.deleteIfExists(tempDir.resolve("manifest.json"));
            Files.deleteIfExists(tempDir.resolve("rules.json"));
            Files.deleteIfExists(tempDir.resolve("flow.json"));
            Files.deleteIfExists(tempDir);
        }
    }

    @Test
    void testGenerateRuntimeFilesForDraft_StylePortraitV1() throws Exception {
        TemplateDraft draft = buildDraft("STYLE_PORTRAIT_V1", "{\"formState\":{\"ai\":{\"variants\":[]}}}");
        Path tempDir = Files.createTempDirectory("designer_runtime_style_");
        try {
            ReflectionTestUtils.invokeMethod(designerService, "generateRuntimeFilesForDraft", draft, tempDir, "1.0.0");
            JsonNode rules = objectMapper.readTree(Files.readString(tempDir.resolve("rules.json")));
            assertEquals("B_IMG2IMG", rules.get("pipelineMode").asText());
        } finally {
            Files.deleteIfExists(tempDir.resolve("manifest.json"));
            Files.deleteIfExists(tempDir.resolve("rules.json"));
            Files.deleteIfExists(tempDir.resolve("flow.json"));
            Files.deleteIfExists(tempDir);
        }
    }

    @Test
    void testGenerateRuntimeFilesForDraft_NewDesignerType_ReusesStylePortraitRules() throws Exception {
        TemplateDraft draft = buildDraft(AdminService.NEW_DESIGNER_TYPE, "{\"formState\":{\"ai\":{\"variants\":[]}}}");
        Path tempDir = Files.createTempDirectory("designer_runtime_new_");
        try {
            ReflectionTestUtils.invokeMethod(designerService, "generateRuntimeFilesForDraft", draft, tempDir, "1.0.0");
            JsonNode rules = objectMapper.readTree(Files.readString(tempDir.resolve("rules.json")));
            assertEquals("B_IMG2IMG", rules.get("pipelineMode").asText());
        } finally {
            Files.deleteIfExists(tempDir.resolve("manifest.json"));
            Files.deleteIfExists(tempDir.resolve("rules.json"));
            Files.deleteIfExists(tempDir.resolve("flow.json"));
            Files.deleteIfExists(tempDir);
        }
    }

    /** Phase 5：NEW_DESIGNER_TYPE 与 STYLE_PORTRAIT_V1 共用分支时，同输入应产出相同 rules.json。 */
    @Test
    void testGenerateRuntimeFilesForDraft_NewDesignerType_RulesJsonEqualsStylePortrait() throws Exception {
        String editorState = "{\"formState\":{\"ai\":{\"variants\":[{\"name\":\"v1\",\"prompt\":\"p\"}]}}}";
        Path dirStyle = Files.createTempDirectory("designer_cmp_style_");
        Path dirNew = Files.createTempDirectory("designer_cmp_new_");
        try {
            TemplateDraft styleDraft = buildDraft("STYLE_PORTRAIT_V1", editorState);
            TemplateDraft newDraft = buildDraft(AdminService.NEW_DESIGNER_TYPE, editorState);
            ReflectionTestUtils.invokeMethod(designerService, "generateRuntimeFilesForDraft", styleDraft, dirStyle, "1.0.0");
            ReflectionTestUtils.invokeMethod(designerService, "generateRuntimeFilesForDraft", newDraft, dirNew, "1.0.0");
            JsonNode rulesStyle = objectMapper.readTree(Files.readString(dirStyle.resolve("rules.json")));
            JsonNode rulesNew = objectMapper.readTree(Files.readString(dirNew.resolve("rules.json")));
            assertEquals(rulesStyle, rulesNew);
        } finally {
            for (Path base : new Path[] { dirStyle, dirNew }) {
                Files.deleteIfExists(base.resolve("manifest.json"));
                Files.deleteIfExists(base.resolve("rules.json"));
                Files.deleteIfExists(base.resolve("flow.json"));
                Files.deleteIfExists(base);
            }
        }
    }

    @Test
    void testGenerateRuntimeFilesForDraft_UnsupportedDesignerType_FailsFast() throws Exception {
        TemplateDraft draft = buildDraft("GENERIC_V1", "{}");
        Path tempDir = Files.createTempDirectory("designer_runtime_invalid_");
        try {
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                    ReflectionTestUtils.invokeMethod(designerService, "generateRuntimeFilesForDraft", draft, tempDir, "1.0.0")
            );
            assertTrue(ex.getMessage().contains("Unsupported designerType"));
        } finally {
            Files.deleteIfExists(tempDir.resolve("manifest.json"));
            Files.deleteIfExists(tempDir.resolve("rules.json"));
            Files.deleteIfExists(tempDir.resolve("flow.json"));
            Files.deleteIfExists(tempDir);
        }
    }

    @Test
    void testPublishDraft_UploadsToOssAndWritesPackageObjectKey() throws Exception {
        TemplateDraft draft = buildDraft("STYLE_PORTRAIT_V1", "{\"formState\":{\"ai\":{\"variants\":[]}}}");
        TemplateVersion baseVersion = new TemplateVersion();
        baseVersion.setId(20L);
        baseVersion.setTemplate(draft.getTemplate());
        baseVersion.setVersion("0.9.0");
        baseVersion.setPackageObjectKey("templates/tpl_test/0.9.0/package.zip");
        draft.setBaseVersion(baseVersion);

        TemplateDesignerExportService exportServiceMock = Mockito.mock(TemplateDesignerExportService.class);
        TemplateDesignerService publishService = new TemplateDesignerService(
                draftRepository,
                assetRepository,
                buildRepository,
                templateRepository,
                versionRepository,
                adminService,
                objectStorageService,
                restTemplate,
                exportServiceMock,
                Mockito.mock(TemplateTypeRoutingService.class),
                new TemplateTypeRegistry()
        );
        ReflectionTestUtils.setField(publishService, "templatePackageKeyPrefix", "templates");
        ReflectionTestUtils.setField(publishService, "designerPackageUrlSignExpireMinutes", 60);

        byte[] baseZip = buildValidTemplateZip("tpl_test", "0.9.0");
        byte[] outZip = buildValidTemplateZip("tpl_test", "1.2.3");

        when(draftRepository.findById(10L)).thenReturn(Optional.of(draft));
        when(objectStorageService.getObject("templates/tpl_test/0.9.0/package.zip")).thenReturn(baseZip);
        when(exportServiceMock.exportZip(anyString(), anyString(), anyString(), any(byte[].class), anyString()))
                .thenReturn(outZip);
        when(objectStorageService.signGetUrl(eq("templates/tpl_test/1.2.3/package.zip"), any(Duration.class)))
                .thenReturn("https://signed.example/templates/tpl_test/1.2.3/package.zip");
        when(buildRepository.save(any(TemplateBuild.class))).thenAnswer(inv -> {
            TemplateBuild b = inv.getArgument(0);
            b.setId(101L);
            return b;
        });
        when(versionRepository.save(any(TemplateVersion.class))).thenAnswer(inv -> {
            TemplateVersion v = inv.getArgument(0);
            v.setId(202L);
            return v;
        });

        TemplateDesignerService.PublishRequest req = new TemplateDesignerService.PublishRequest();
        req.setVersionSemver("1.2.3");
        req.setActivate(false);

        TemplateDesignerService.PublishResponse resp = publishService.publishDraft(10L, req);

        verify(objectStorageService).putObject(eq("templates/tpl_test/1.2.3/package.zip"), eq(outZip), eq("application/zip"));
        verify(buildRepository).save(any(TemplateBuild.class));
        verify(versionRepository).save(any(TemplateVersion.class));
        assertEquals(101L, resp.getBuildId());
        assertEquals(202L, resp.getVersionId());
        assertEquals("https://signed.example/templates/tpl_test/1.2.3/package.zip", resp.getZipUrl());
    }

    private byte[] buildValidTemplateZip(String templateCode, String versionSemver) throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(baos)) {
            String manifest = "{\"templateCode\":\"" + templateCode + "\",\"versionSemver\":\"" + versionSemver + "\"}";
            addZipEntry(zos, "manifest.json", manifest);
            addZipEntry(zos, "rules.json", "{\"steps\":[{\"capability\":\"C_CUTOUT_COMPOSE\"}]}");
            addZipEntry(zos, "flow.json", "{\"nodes\":[]}");
            addZipEntry(zos, "ai.json", "{}");
            addZipEntry(zos, "assets/.keep", "");
        }
        return baos.toByteArray();
    }

    private void addZipEntry(ZipOutputStream zos, String name, String content) throws Exception {
        ZipEntry entry = new ZipEntry(name);
        zos.putNextEntry(entry);
        zos.write(content.getBytes());
        zos.closeEntry();
    }

    private TemplateDraft buildDraft(String designerType, String editorStateJson) {
        Template template = new Template();
        template.setId(1L);
        template.setCode("tpl_test");
        template.setName("tpl");
        template.setDesignerType(designerType);
        template.setStatus("ACTIVE");

        TemplateDraft draft = new TemplateDraft();
        draft.setId(10L);
        draft.setTemplate(template);
        draft.setEditorStateJson(editorStateJson);
        draft.setSchemaVersion("1");
        draft.setStatus("DRAFT");
        return draft;
    }
}
