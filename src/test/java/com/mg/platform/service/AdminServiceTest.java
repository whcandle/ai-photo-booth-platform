package com.mg.platform.service;

import com.mg.platform.domain.Template;
import com.mg.platform.domain.TemplateType;
import com.mg.platform.domain.TemplateVersion;
import com.mg.platform.repo.ActivityTemplateRepository;
import com.mg.platform.repo.TemplateRepository;
import com.mg.platform.repo.TemplateTypeRepository;
import com.mg.platform.repo.TemplateVersionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminServiceTest {

    @Mock
    private TemplateRepository templateRepository;

    @Mock
    private TemplateVersionRepository templateVersionRepository;

    @Mock
    private ActivityTemplateRepository activityTemplateRepository;

    @Mock
    private TemplateTypeRepository templateTypeRepository;

    private AdminService adminService;

    private Template testTemplate;
    private TemplateVersion testTemplateVersion;

    @BeforeEach
    void setUp() {
        TemplateTypeRoutingService routingService = new TemplateTypeRoutingService(templateTypeRepository);
        adminService = new AdminService(
                templateRepository,
                templateVersionRepository,
                activityTemplateRepository,
                routingService
        );

        List<String> allowedCodes = List.of(
                "GENERIC_V1",
                "ID_PHOTO_V1",
                "STYLE_PORTRAIT_V1",
                AdminService.NEW_DESIGNER_TYPE
        );
        lenient().when(templateTypeRepository.findEnabledCodesOrdered()).thenReturn(allowedCodes);
        for (String code : allowedCodes) {
            lenient().when(templateTypeRepository.findByCodeAndNotDeleted(code))
                    .thenReturn(Optional.of(enabledTemplateTypeRow(code)));
        }

        testTemplate = new Template();
        testTemplate.setId(1L);
        testTemplate.setCode("template-001");
        testTemplate.setName("Test Template");
        testTemplate.setStatus("ACTIVE");
        testTemplate.setCreatedAt(LocalDateTime.now());
        testTemplate.setUpdatedAt(LocalDateTime.now());

        testTemplateVersion = new TemplateVersion();
        testTemplateVersion.setId(1L);
        testTemplateVersion.setTemplate(testTemplate);
        testTemplateVersion.setVersion("1.0.0");
        testTemplateVersion.setPackageUrl("https://example.com/package.zip");
        testTemplateVersion.setPackageObjectKey("templates/template-001/1.0.0/package.zip");
        testTemplateVersion.setChecksum("a1b2c3d4e5f6");
        testTemplateVersion.setStatus("ACTIVE");
        testTemplateVersion.setCreatedAt(LocalDateTime.now());
        testTemplateVersion.setUpdatedAt(LocalDateTime.now());
    }

    @Test
    void testCreateTemplate_DefaultDesignerTypeWhenNull() {
        // Given
        AdminService.CreateTemplateRequest request = new AdminService.CreateTemplateRequest();
        request.setCode("tpl-null");
        request.setName("Template Null");
        request.setDescription("desc");
        request.setType("IMAGE");
        request.setDesignerType(null);
        request.setContentJson("{\"a\":1}");
        request.setCoverUrl("https://example.com/cover.png");

        when(templateRepository.save(any(Template.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // When
        Template result = adminService.createTemplate(request);

        // Then
        assertNotNull(result);
        assertEquals("GENERIC_V1", result.getDesignerType());
        assertNotEquals(AdminService.NEW_DESIGNER_TYPE, result.getDesignerType());
    }

    @Test
    void testCreateTemplate_DefaultDesignerTypeWhenBlank() {
        // Given
        AdminService.CreateTemplateRequest request = new AdminService.CreateTemplateRequest();
        request.setCode("tpl-blank");
        request.setName("Template Blank");
        request.setDescription("desc");
        request.setType("IMAGE");
        request.setDesignerType("   ");
        request.setContentJson("{\"a\":1}");
        request.setCoverUrl("https://example.com/cover.png");

        when(templateRepository.save(any(Template.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // When
        Template result = adminService.createTemplate(request);

        // Then
        assertNotNull(result);
        assertEquals("GENERIC_V1", result.getDesignerType());
        assertNotEquals(AdminService.NEW_DESIGNER_TYPE, result.getDesignerType());
    }

    @Test
    void testCreateTemplate_InvalidDesignerTypeThrows() {
        when(templateTypeRepository.findByCodeAndNotDeleted("UNKNOWN_TYPE")).thenReturn(Optional.empty());

        AdminService.CreateTemplateRequest request = new AdminService.CreateTemplateRequest();
        request.setCode("tpl-invalid");
        request.setName("Template Invalid");
        request.setDescription("desc");
        request.setType("IMAGE");
        request.setDesignerType("UNKNOWN_TYPE");
        request.setContentJson("{\"a\":1}");
        request.setCoverUrl("https://example.com/cover.png");

        RuntimeException ex = assertThrows(RuntimeException.class, () -> adminService.createTemplate(request));
        assertTrue(ex.getMessage().contains("Invalid designerType"));
        assertTrue(ex.getMessage().contains("GENERIC_V1"));
    }

    /** 回归：字典行存在但 enabled=false 时，创建模板应失败（与不在字典等价）。 */
    @Test
    void testCreateTemplate_DisabledDesignerTypeInDictionary_throws() {
        TemplateType disabled = enabledTemplateTypeRow("ID_PHOTO_V1");
        disabled.setEnabled(false);
        when(templateTypeRepository.findByCodeAndNotDeleted("ID_PHOTO_V1")).thenReturn(Optional.of(disabled));

        AdminService.CreateTemplateRequest request = new AdminService.CreateTemplateRequest();
        request.setCode("tpl-dis");
        request.setName("x");
        request.setDescription("d");
        request.setType("IMAGE");
        request.setDesignerType("ID_PHOTO_V1");
        request.setContentJson("{}");
        request.setCoverUrl("https://example.com/c.png");

        RuntimeException ex = assertThrows(RuntimeException.class, () -> adminService.createTemplate(request));
        assertTrue(ex.getMessage().contains("Invalid designerType"));
    }

    @Test
    void testCreateTemplate_WithValidDesignerType_Success() {
        // Given
        AdminService.CreateTemplateRequest request = new AdminService.CreateTemplateRequest();
        request.setCode("tpl-valid");
        request.setName("Template Valid");
        request.setDescription("desc");
        request.setType("IMAGE");
        request.setDesignerType("ID_PHOTO_V1");
        request.setContentJson("{\"a\":1}");
        request.setCoverUrl("https://example.com/cover.png");

        when(templateRepository.save(any(Template.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // When
        Template result = adminService.createTemplate(request);

        // Then
        assertNotNull(result);
        assertEquals("ID_PHOTO_V1", result.getDesignerType());
    }

    @Test
    void testCreateTemplate_WithNewDesignerType_Success() {
        AdminService.CreateTemplateRequest request = new AdminService.CreateTemplateRequest();
        request.setCode("tpl-new-type");
        request.setName("Template New");
        request.setDescription("desc");
        request.setType("IMAGE");
        request.setDesignerType(AdminService.NEW_DESIGNER_TYPE);
        request.setContentJson("{\"a\":1}");
        request.setCoverUrl("https://example.com/cover.png");

        when(templateRepository.save(any(Template.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Template result = adminService.createTemplate(request);

        assertNotNull(result);
        assertEquals(AdminService.NEW_DESIGNER_TYPE, result.getDesignerType());
    }

    @Test
    void testCreateTemplate_WithStylePortraitV1_Success() {
        AdminService.CreateTemplateRequest request = new AdminService.CreateTemplateRequest();
        request.setCode("tpl-style");
        request.setName("Style");
        request.setDescription("desc");
        request.setType("IMAGE");
        request.setDesignerType("STYLE_PORTRAIT_V1");
        request.setContentJson("{\"a\":1}");
        request.setCoverUrl("https://example.com/cover.png");

        when(templateRepository.save(any(Template.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Template result = adminService.createTemplate(request);

        assertNotNull(result);
        assertEquals("STYLE_PORTRAIT_V1", result.getDesignerType());
    }

    @Test
    void testCreateTemplateVersion_WithPackageObjectKey_Success() {
        // Given
        Long templateId = 1L;
        AdminService.CreateVersionRequest request = new AdminService.CreateVersionRequest();
        request.setVersion("2.0.0");
        request.setPackageUrl("https://example.com/package2.zip");
        request.setPackageObjectKey("templates/template-001/2.0.0/package.zip");
        request.setChecksum("b2c3d4e5f6g7");
        request.setManifestJson("{\"name\":\"test\"}");

        when(templateRepository.findByIdNotDeleted(templateId))
                .thenReturn(Optional.of(testTemplate));
        when(templateVersionRepository.save(any(TemplateVersion.class)))
                .thenAnswer(invocation -> {
                    TemplateVersion version = invocation.getArgument(0);
                    version.setId(2L);
                    return version;
                });

        // When
        TemplateVersion result = adminService.createTemplateVersion(templateId, request);

        // Then
        assertNotNull(result);
        assertEquals("2.0.0", result.getVersion());
        assertEquals("https://example.com/package2.zip", result.getPackageUrl());
        assertEquals("templates/template-001/2.0.0/package.zip", result.getPackageObjectKey());
        assertEquals("b2c3d4e5f6g7", result.getChecksum());
        assertEquals("ACTIVE", result.getStatus());

        verify(templateRepository, times(1)).findByIdNotDeleted(templateId);
        verify(templateVersionRepository, times(1)).save(any(TemplateVersion.class));
    }

    @Test
    void testCreateTemplateVersion_WithNullPackageObjectKey_Success() {
        // Given
        Long templateId = 1L;
        AdminService.CreateVersionRequest request = new AdminService.CreateVersionRequest();
        request.setVersion("2.0.0");
        request.setPackageUrl("https://example.com/package2.zip");
        request.setPackageObjectKey(null); // null 值
        request.setChecksum("b2c3d4e5f6g7");

        when(templateRepository.findByIdNotDeleted(templateId))
                .thenReturn(Optional.of(testTemplate));
        when(templateVersionRepository.save(any(TemplateVersion.class)))
                .thenAnswer(invocation -> {
                    TemplateVersion version = invocation.getArgument(0);
                    version.setId(2L);
                    return version;
                });

        // When
        TemplateVersion result = adminService.createTemplateVersion(templateId, request);

        // Then
        assertNotNull(result);
        assertNull(result.getPackageObjectKey()); // 验证 null 值也能正确处理
        assertEquals("https://example.com/package2.zip", result.getPackageUrl()); // packageUrl 仍然存在

        verify(templateRepository, times(1)).findByIdNotDeleted(templateId);
        verify(templateVersionRepository, times(1)).save(any(TemplateVersion.class));
    }

    @Test
    void testCreateTemplateVersion_PackageUrlPreserved() {
        // Given: 同时提供 packageUrl 和 packageObjectKey
        Long templateId = 1L;
        AdminService.CreateVersionRequest request = new AdminService.CreateVersionRequest();
        request.setVersion("2.0.0");
        request.setPackageUrl("https://example.com/package2.zip");
        request.setPackageObjectKey("templates/template-001/2.0.0/package.zip");
        request.setChecksum("b2c3d4e5f6g7");

        when(templateRepository.findByIdNotDeleted(templateId))
                .thenReturn(Optional.of(testTemplate));
        when(templateVersionRepository.save(any(TemplateVersion.class)))
                .thenAnswer(invocation -> {
                    TemplateVersion version = invocation.getArgument(0);
                    version.setId(2L);
                    return version;
                });

        // When
        TemplateVersion result = adminService.createTemplateVersion(templateId, request);

        // Then: 验证两个字段都保留了
        assertEquals("https://example.com/package2.zip", result.getPackageUrl());
        assertEquals("templates/template-001/2.0.0/package.zip", result.getPackageObjectKey());
    }

    @Test
    void testUpdateTemplateVersion_WithPackageObjectKey_Success() {
        // Given
        Long templateId = 1L;
        Long versionId = 1L;
        AdminService.UpdateVersionRequest request = new AdminService.UpdateVersionRequest();
        request.setPackageObjectKey("templates/template-001/1.0.0/updated.zip");
        request.setPackageUrl("https://example.com/updated.zip");
        request.setChecksum("updated-checksum");

        when(templateRepository.findByIdNotDeleted(templateId))
                .thenReturn(Optional.of(testTemplate));
        when(templateVersionRepository.findById(versionId))
                .thenReturn(Optional.of(testTemplateVersion));
        when(templateVersionRepository.save(any(TemplateVersion.class)))
                .thenReturn(testTemplateVersion);

        // When
        TemplateVersion result = adminService.updateTemplateVersion(templateId, versionId, request);

        // Then
        assertNotNull(result);
        assertEquals("templates/template-001/1.0.0/updated.zip", result.getPackageObjectKey());
        assertEquals("https://example.com/updated.zip", result.getPackageUrl());
        assertEquals("updated-checksum", result.getChecksum());

        verify(templateVersionRepository, times(1)).findById(versionId);
        verify(templateVersionRepository, times(1)).save(any(TemplateVersion.class));
    }

    @Test
    void testUpdateTemplateVersion_OnlyPackageObjectKey_Success() {
        // Given: 只更新 packageObjectKey，不更新其他字段
        Long templateId = 1L;
        Long versionId = 1L;
        AdminService.UpdateVersionRequest request = new AdminService.UpdateVersionRequest();
        request.setPackageObjectKey("templates/template-001/1.0.0/new-key.zip");
        // 不设置 packageUrl 和 checksum

        when(templateRepository.findByIdNotDeleted(templateId))
                .thenReturn(Optional.of(testTemplate));
        when(templateVersionRepository.findById(versionId))
                .thenReturn(Optional.of(testTemplateVersion));
        when(templateVersionRepository.save(any(TemplateVersion.class)))
                .thenReturn(testTemplateVersion);

        // When
        TemplateVersion result = adminService.updateTemplateVersion(templateId, versionId, request);

        // Then
        assertEquals("templates/template-001/1.0.0/new-key.zip", result.getPackageObjectKey());
        // 原有字段保持不变
        assertEquals("https://example.com/package.zip", result.getPackageUrl());
        assertEquals("a1b2c3d4e5f6", result.getChecksum());
    }

    @Test
    void testUpdateTemplateVersion_WithNullPackageObjectKey_PreservesOldValue() {
        // Given: packageObjectKey 为 null，应该保留旧值
        Long templateId = 1L;
        Long versionId = 1L;
        AdminService.UpdateVersionRequest request = new AdminService.UpdateVersionRequest();
        request.setPackageObjectKey(null);
        request.setChecksum("new-checksum");

        when(templateRepository.findByIdNotDeleted(templateId))
                .thenReturn(Optional.of(testTemplate));
        when(templateVersionRepository.findById(versionId))
                .thenReturn(Optional.of(testTemplateVersion));
        when(templateVersionRepository.save(any(TemplateVersion.class)))
                .thenReturn(testTemplateVersion);

        // When
        TemplateVersion result = adminService.updateTemplateVersion(templateId, versionId, request);

        // Then: packageObjectKey 为 null 时不更新，保留原值
        assertEquals("templates/template-001/1.0.0/package.zip", result.getPackageObjectKey());
        assertEquals("new-checksum", result.getChecksum());
        assertEquals(testTemplate.getDesignerType(), result.getTemplate().getDesignerType());
    }

    @Test
    void testUpdateTemplateVersion_RequestHasNoDesignerTypeField() {
        // 当前项目策略：designerType 是模板根属性，创建后固定；
        // 模板版本更新请求不暴露 designerType，避免被误修改。
        boolean hasDesignerTypeField = Arrays.stream(AdminService.UpdateVersionRequest.class.getDeclaredFields())
                .anyMatch(f -> "designerType".equals(f.getName()));
        assertFalse(hasDesignerTypeField);
    }

    /**
     * Phase 5：无模板更新 API；版本更新不得改变模板根属性 designerType（含禁止改为 NEW_DESIGNER_TYPE / 从新类型改走）。
     */
    @Test
    void testUpdateTemplateVersion_PreservesTemplateDesignerType_IdPhotoV1() {
        testTemplate.setDesignerType("ID_PHOTO_V1");
        Long templateId = 1L;
        Long versionId = 1L;
        AdminService.UpdateVersionRequest request = new AdminService.UpdateVersionRequest();
        request.setPackageUrl("https://example.com/updated.zip");

        when(templateRepository.findByIdNotDeleted(templateId))
                .thenReturn(Optional.of(testTemplate));
        when(templateVersionRepository.findById(versionId))
                .thenReturn(Optional.of(testTemplateVersion));
        when(templateVersionRepository.save(any(TemplateVersion.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        TemplateVersion result = adminService.updateTemplateVersion(templateId, versionId, request);

        assertNotNull(result.getTemplate());
        assertEquals("ID_PHOTO_V1", result.getTemplate().getDesignerType());
    }

    @Test
    void testUpdateTemplateVersion_PreservesTemplateDesignerType_NewDesignerType() {
        testTemplate.setDesignerType(AdminService.NEW_DESIGNER_TYPE);
        Long templateId = 1L;
        Long versionId = 1L;
        AdminService.UpdateVersionRequest request = new AdminService.UpdateVersionRequest();
        request.setChecksum("new-sha");

        when(templateRepository.findByIdNotDeleted(templateId))
                .thenReturn(Optional.of(testTemplate));
        when(templateVersionRepository.findById(versionId))
                .thenReturn(Optional.of(testTemplateVersion));
        when(templateVersionRepository.save(any(TemplateVersion.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        TemplateVersion result = adminService.updateTemplateVersion(templateId, versionId, request);

        assertEquals(AdminService.NEW_DESIGNER_TYPE, result.getTemplate().getDesignerType());
    }

    @Test
    void testListTemplateVersions_ReturnsPackageObjectKey() {
        // Given
        Long templateId = 1L;
        TemplateVersion version2 = new TemplateVersion();
        version2.setId(2L);
        version2.setTemplate(testTemplate);
        version2.setVersion("2.0.0");
        version2.setPackageUrl("https://example.com/package2.zip");
        version2.setPackageObjectKey("templates/template-001/2.0.0/package.zip");
        version2.setChecksum("b2c3d4e5f6g7");
        version2.setStatus("ACTIVE");

        when(templateRepository.findByIdNotDeleted(templateId))
                .thenReturn(Optional.of(testTemplate));
        when(templateVersionRepository.findByTemplateIdOrderByIdDesc(templateId))
                .thenReturn(Arrays.asList(version2, testTemplateVersion));

        // When
        List<TemplateVersion> result = adminService.listTemplateVersions(templateId);

        // Then
        assertNotNull(result);
        assertEquals(2, result.size());

        // 验证第一个版本包含 packageObjectKey
        TemplateVersion v1 = result.get(0);
        assertNotNull(v1.getPackageObjectKey());
        assertEquals("templates/template-001/2.0.0/package.zip", v1.getPackageObjectKey());
        assertNotNull(v1.getPackageUrl()); // packageUrl 也保留

        // 验证第二个版本包含 packageObjectKey
        TemplateVersion v2 = result.get(1);
        assertNotNull(v2.getPackageObjectKey());
        assertEquals("templates/template-001/1.0.0/package.zip", v2.getPackageObjectKey());
    }

    @Test
    void testListTemplateVersions_WithNullPackageObjectKey() {
        // Given: 某些版本可能没有 packageObjectKey
        Long templateId = 1L;
        testTemplateVersion.setPackageObjectKey(null);

        when(templateRepository.findByIdNotDeleted(templateId))
                .thenReturn(Optional.of(testTemplate));
        when(templateVersionRepository.findByTemplateIdOrderByIdDesc(templateId))
                .thenReturn(Arrays.asList(testTemplateVersion));

        // When
        List<TemplateVersion> result = adminService.listTemplateVersions(templateId);

        // Then
        assertNotNull(result);
        assertEquals(1, result.size());
        assertNull(result.get(0).getPackageObjectKey()); // null 值也能正常返回
        assertNotNull(result.get(0).getPackageUrl()); // packageUrl 仍然存在
    }

    private static TemplateType enabledTemplateTypeRow(String code) {
        TemplateType t = new TemplateType();
        t.setCode(code);
        t.setEnabled(true);
        t.setName(code);
        t.setSortOrder(0);
        return t;
    }
}
