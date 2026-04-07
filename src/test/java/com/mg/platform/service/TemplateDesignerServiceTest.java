package com.mg.platform.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mg.platform.domain.Template;
import com.mg.platform.domain.TemplateDraft;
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

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * 回归：运行时生成 rules/manifest/flow 的分支与策略化前一致（ID_PHOTO / STYLE_PORTRAIT / NEW_DESIGNER_TYPE）。
 */
@ExtendWith(MockitoExtension.class)
class TemplateDesignerServiceTest {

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
