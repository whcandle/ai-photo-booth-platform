package com.mg.platform.service;

import com.mg.platform.domain.Template;
import com.mg.platform.domain.TemplateType;
import com.mg.platform.domain.TemplateVersion;
import com.mg.platform.domain.User;
import com.mg.platform.repo.ActivityTemplateRepository;
import com.mg.platform.repo.TemplateRepository;
import com.mg.platform.repo.TemplateTypeRepository;
import com.mg.platform.repo.TemplateVersionRepository;
import com.mg.platform.storage.ObjectStorageService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.mg.platform.web.admin.dto.AdminTemplateActiveVersionDto;
import com.mg.platform.web.admin.dto.AdminTemplateListItemDto;
import com.mg.platform.web.admin.dto.AdminTemplateListPageDto;
import com.mg.platform.testsupport.TemplatePackageZipFixture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.ArgumentCaptor;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.test.util.ReflectionTestUtils;

import java.security.MessageDigest;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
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

    @Mock
    private ObjectStorageService objectStorageService;

    private AdminService adminService;

    private String expectedChecksumTemplate001_v200;

    private Template testTemplate;
    private TemplateVersion testTemplateVersion;

    @BeforeEach
    void setUp() throws Exception {
        TemplateTypeRoutingService routingService = new TemplateTypeRoutingService(templateTypeRepository);
        adminService = new AdminService(
                templateRepository,
                templateVersionRepository,
                activityTemplateRepository,
                routingService,
                templateTypeRepository,
                objectStorageService
        );
        ReflectionTestUtils.setField(adminService, "adminPackageUrlSignExpireMinutes", 10080);

        byte[] zipV2 = TemplatePackageZipFixture.minimalValidZip("template-001", "2.0.0");
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        expectedChecksumTemplate001_v200 = toHex(digest.digest(zipV2));

        lenient()
                .when(objectStorageService.getObject(eq("templates/template-001/2.0.0/package.zip")))
                .thenReturn(zipV2);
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

    private static String toHex(byte[] hash) {
        StringBuilder sb = new StringBuilder();
        for (byte b : hash) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }

    @Test
    void listTemplatesPage_mapsDesignerTypeName_activeVersion_andCreatedBy() {
        Template t = new Template();
        t.setId(1L);
        t.setCode("tpl_x");
        t.setName("N");
        t.setType("IMAGE");
        t.setDesignerType("GENERIC_V1");
        t.setStatus("ACTIVE");
        t.setCoverUrl("https://cdn/cover.png");
        t.setCreatedAt(LocalDateTime.of(2025, 1, 1, 0, 0));
        t.setUpdatedAt(LocalDateTime.of(2025, 1, 2, 0, 0));
        User u = new User();
        u.setDisplayName("Alice");
        u.setEmail("a@ex.com");
        t.setCreatedBy(u);

        when(templateRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(t), PageRequest.of(0, 20), 1L));

        TemplateType tt = new TemplateType();
        tt.setCode("GENERIC_V1");
        tt.setName("通用模板");
        when(templateTypeRepository.findAllByDeletedAtIsNullOrderBySortOrderAscCodeAsc())
                .thenReturn(List.of(tt));

        TemplateVersion v = new TemplateVersion();
        v.setId(99L);
        v.setVersion("1.0.0");
        v.setChecksum("deadbeef");
        v.setStatus("ACTIVE");
        v.setTemplate(t);
        v.setCreatedAt(LocalDateTime.of(2024, 6, 1, 0, 0));
        v.setUpdatedAt(LocalDateTime.of(2024, 12, 1, 0, 0));
        when(templateVersionRepository.findByTemplate_IdInAndStatus(anyList(), eq("ACTIVE")))
                .thenReturn(List.of(v));

        AdminTemplateListPageDto page =
                adminService.listTemplatesPage(false, 0, 20, null, null, null, null, null, null);

        assertEquals(1, page.getContent().size());
        assertEquals(1L, page.getTotalElements());
        assertEquals(1, page.getTotalPages());
        assertEquals("通用模板", page.getContent().get(0).getDesignerTypeName());
        assertEquals("https://cdn/cover.png", page.getContent().get(0).getCoverUrl());
        assertEquals("Alice", page.getContent().get(0).getCreatedByName());
        assertNotNull(page.getContent().get(0).getActiveVersion());
        assertEquals("1.0.0", page.getContent().get(0).getActiveVersion().getVersion());
        assertEquals("deadbeef", page.getContent().get(0).getActiveVersion().getChecksum());
        assertNull(page.getContent().get(0).getDeletedAt());
    }

    @Test
    void listTemplatesPage_picksNewestActiveByUpdatedAt() {
        Template t = new Template();
        t.setId(2L);
        t.setCode("tpl_multi");
        t.setName("M");
        t.setType("IMAGE");
        t.setDesignerType("GENERIC_V1");
        t.setStatus("ACTIVE");
        t.setCreatedAt(LocalDateTime.now().minusDays(2));
        t.setUpdatedAt(LocalDateTime.now().minusDays(1));

        when(templateRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(t), PageRequest.of(0, 10), 1L));
        when(templateTypeRepository.findAllByDeletedAtIsNullOrderBySortOrderAscCodeAsc())
                .thenReturn(Collections.emptyList());

        TemplateVersion older = new TemplateVersion();
        older.setId(1L);
        older.setVersion("0.9.0");
        older.setChecksum("old");
        older.setStatus("ACTIVE");
        older.setTemplate(t);
        older.setUpdatedAt(LocalDateTime.of(2024, 1, 1, 0, 0));

        TemplateVersion newer = new TemplateVersion();
        newer.setId(2L);
        newer.setVersion("1.0.0");
        newer.setChecksum("new");
        newer.setStatus("ACTIVE");
        newer.setTemplate(t);
        newer.setUpdatedAt(LocalDateTime.of(2025, 1, 1, 0, 0));

        when(templateVersionRepository.findByTemplate_IdInAndStatus(anyList(), eq("ACTIVE")))
                .thenReturn(List.of(older, newer));

        AdminTemplateListPageDto page =
                adminService.listTemplatesPage(false, 0, 10, null, null, null, null, null, null);
        assertEquals("1.0.0", page.getContent().get(0).getActiveVersion().getVersion());
        assertEquals("new", page.getContent().get(0).getActiveVersion().getChecksum());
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
    void testCreateTemplateVersion_WithPackageObjectKey_Success() throws Exception {
        // Given
        Long templateId = 1L;
        AdminService.CreateVersionRequest request = new AdminService.CreateVersionRequest();
        request.setVersion("2.0.0");
        request.setPackageUrl("https://example.com/package2.zip");
        request.setPackageObjectKey("templates/template-001/2.0.0/package.zip");
        request.setChecksum(null);
        request.setManifestJson("{\"name\":\"test\"}");

        when(templateRepository.findByIdNotDeleted(templateId))
                .thenReturn(Optional.of(testTemplate));
        when(templateVersionRepository.save(any(TemplateVersion.class)))
                .thenAnswer(invocation -> {
                    TemplateVersion version = invocation.getArgument(0);
                    version.setId(2L);
                    return version;
                });

        doNothing().when(objectStorageService).putObject(anyString(), any(), anyString());

        // When
        TemplateVersion result = adminService.createTemplateVersion(templateId, request);

        // Then: 包经 rewrite 后写入版本专属 key，checksum 以最终字节为准
        assertNotNull(result);
        assertEquals("2.0.0", result.getVersion());
        assertEquals("https://example.com/package2.zip", result.getPackageUrl());
        assertEquals("templates/template-001/2.0.0/package.zip", result.getPackageObjectKey());
        assertEquals("ACTIVE", result.getStatus());
        assertEquals(Boolean.FALSE, result.getUsedDefaultBaselinePackage());

        ArgumentCaptor<byte[]> zipCaptor = ArgumentCaptor.forClass(byte[].class);
        verify(objectStorageService).putObject(eq("templates/template-001/2.0.0/package.zip"), zipCaptor.capture(), eq("application/zip"));
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        assertEquals(toHex(md.digest(zipCaptor.getValue())), result.getChecksum());

        verify(templateRepository, times(1)).findByIdNotDeleted(templateId);
        verify(templateVersionRepository, times(1)).save(any(TemplateVersion.class));
    }

    @Test
    void testCreateTemplateVersion_DefaultBaseline_WritesManifestJsonWhenFrontendSendsEmptyObject() throws Exception {
        Template t = new Template();
        t.setId(1L);
        t.setCode("template-001");
        t.setName("Test Template");
        t.setStatus("ACTIVE");
        t.setDesignerType("GENERIC_V1");
        t.setCreatedAt(LocalDateTime.now());
        t.setUpdatedAt(LocalDateTime.now());

        TemplateType tt = enabledTemplateTypeRow("GENERIC_V1");
        tt.setDefaultPackageObjectKey("template-types/GENERIC_V1/default.zip");
        when(templateTypeRepository.findByCodeAndNotDeleted("GENERIC_V1")).thenReturn(Optional.of(tt));

        byte[] baselineZip = TemplatePackageZipFixture.minimalValidZip("template-001", "0.0.1");
        when(objectStorageService.getObject("template-types/GENERIC_V1/default.zip")).thenReturn(baselineZip);
        doNothing().when(objectStorageService).putObject(anyString(), any(), anyString());
        when(objectStorageService.signGetUrl(anyString(), any(Duration.class))).thenReturn("https://signed/baseline");

        when(templateRepository.findByIdNotDeleted(1L)).thenReturn(Optional.of(t));
        when(templateVersionRepository.save(any(TemplateVersion.class))).thenAnswer(invocation -> {
            TemplateVersion v = invocation.getArgument(0);
            v.setId(99L);
            return v;
        });

        AdminService.CreateVersionRequest request = new AdminService.CreateVersionRequest();
        request.setVersion("6.0.2");
        request.setPackageObjectKey(null);
        request.setManifestJson("{}");

        adminService.createTemplateVersion(1L, request);

        ArgumentCaptor<TemplateVersion> verCap = ArgumentCaptor.forClass(TemplateVersion.class);
        verify(templateVersionRepository).save(verCap.capture());
        String mj = verCap.getValue().getManifestJson();
        assertNotNull(mj);
        assertTrue(mj.contains("template-001"), () -> "expected templateCode in manifest_json: " + mj);
        assertTrue(mj.contains("6.0.2"), () -> "expected version in manifest_json: " + mj);
    }

    @Test
    void testCreateTemplateVersion_WithoutPackageObjectKey_SuccessPlaceholder() {
        Long templateId = 1L;
        AdminService.CreateVersionRequest request = new AdminService.CreateVersionRequest();
        request.setVersion("2.0.0");
        request.setPackageUrl("https://example.com/package2.zip");
        request.setPackageObjectKey(null);
        request.setChecksum(null);
        request.setManifestJson(null);

        when(templateRepository.findByIdNotDeleted(templateId)).thenReturn(Optional.of(testTemplate));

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
        assertNull(result.getPackageObjectKey());
        assertNull(result.getChecksum());
        assertEquals("{}", result.getManifestJson());
        assertEquals("ACTIVE", result.getStatus());

        verify(templateRepository, times(1)).findByIdNotDeleted(templateId);
        verify(objectStorageService, never()).getObject(any());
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
        request.setChecksum(null);

        when(templateRepository.findByIdNotDeleted(templateId))
                .thenReturn(Optional.of(testTemplate));
        when(templateVersionRepository.save(any(TemplateVersion.class)))
                .thenAnswer(invocation -> {
                    TemplateVersion version = invocation.getArgument(0);
                    version.setId(2L);
                    return version;
                });
        doNothing().when(objectStorageService).putObject(anyString(), any(), anyString());

        // When
        TemplateVersion result = adminService.createTemplateVersion(templateId, request);

        // Then: 验证两个字段都保留了
        assertEquals("https://example.com/package2.zip", result.getPackageUrl());
        assertEquals("templates/template-001/2.0.0/package.zip", result.getPackageObjectKey());
        assertEquals(Boolean.FALSE, result.getUsedDefaultBaselinePackage());
    }

    @Test
    void testCreateTemplateVersion_PlaceholderPackageObjectKey_Throws() {
        Long templateId = 1L;
        AdminService.CreateVersionRequest request = new AdminService.CreateVersionRequest();
        request.setVersion("2.0.0");
        request.setPackageUrl(null);
        request.setPackageObjectKey("PENDING");
        request.setChecksum(null);
        request.setManifestJson("{\"name\":\"draft\"}");

        when(templateRepository.findByIdNotDeleted(templateId)).thenReturn(Optional.of(testTemplate));

        RuntimeException ex =
                assertThrows(RuntimeException.class, () -> adminService.createTemplateVersion(templateId, request));
        assertTrue(
                ex.getMessage()
                        .contains("package_object_key must resolve to a valid OSS object key"));
        verify(objectStorageService, never()).getObject(any());
        verify(templateVersionRepository, never()).save(any(TemplateVersion.class));
    }

    @Test
    void testCreateTemplateVersion_FromOssKey_GeneratesSignedPackageUrl() throws Exception {
        Long templateId = 1L;
        byte[] zip = TemplatePackageZipFixture.minimalValidZip("template-001", "2.0.0");
        when(objectStorageService.getObject("templates/oss/pkg.zip")).thenReturn(zip);
        when(objectStorageService.signGetUrl(eq("templates/template-001/2.0.0/package.zip"), any(Duration.class)))
                .thenReturn("https://signed.final.example/pkg.zip");
        doNothing().when(objectStorageService).putObject(anyString(), any(), anyString());

        AdminService.CreateVersionRequest request = new AdminService.CreateVersionRequest();
        request.setVersion("2.0.0");
        request.setPackageUrl(null);
        request.setPackageObjectKey("templates/oss/pkg.zip");
        request.setChecksum(null);
        request.setManifestJson("{}");

        when(templateRepository.findByIdNotDeleted(templateId)).thenReturn(Optional.of(testTemplate));
        when(templateVersionRepository.save(any(TemplateVersion.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TemplateVersion result = adminService.createTemplateVersion(templateId, request);

        assertEquals("https://signed.final.example/pkg.zip", result.getPackageUrl());
        assertEquals("templates/template-001/2.0.0/package.zip", result.getPackageObjectKey());
        assertEquals(Boolean.FALSE, result.getUsedDefaultBaselinePackage());

        ArgumentCaptor<byte[]> zipCaptor = ArgumentCaptor.forClass(byte[].class);
        verify(objectStorageService).putObject(eq("templates/template-001/2.0.0/package.zip"), zipCaptor.capture(), eq("application/zip"));
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        assertEquals(toHex(md.digest(zipCaptor.getValue())), result.getChecksum());
    }

    @Test
    void testUploadTemplateVersionPackageZip_PutObjectAndWritesKey() throws Exception {
        TemplateVersion v = new TemplateVersion();
        v.setId(1L);
        v.setTemplate(testTemplate);
        v.setVersion("2.0.0");
        v.setStatus("ACTIVE");

        Long templateId = 1L;
        Long versionId = 1L;
        byte[] zip = TemplatePackageZipFixture.minimalValidZip("template-001", "2.0.0");

        when(templateRepository.findByIdNotDeleted(templateId)).thenReturn(Optional.of(testTemplate));
        when(templateVersionRepository.findById(versionId)).thenReturn(Optional.of(v));
        when(templateVersionRepository.save(any(TemplateVersion.class))).thenAnswer(invocation -> invocation.getArgument(0));
        doNothing().when(objectStorageService).putObject(anyString(), any(), anyString());
        when(objectStorageService.signGetUrl(eq("templates/template-001/2.0.0/package.zip"), any(Duration.class)))
                .thenReturn("https://signed.after-upload");

        TemplateVersion result = adminService.uploadTemplateVersionPackageZip(templateId, versionId, zip);

        assertEquals("templates/template-001/2.0.0/package.zip", result.getPackageObjectKey());
        assertEquals("https://signed.after-upload", result.getPackageUrl());
        ArgumentCaptor<byte[]> zipCaptor = ArgumentCaptor.forClass(byte[].class);
        verify(objectStorageService).putObject(eq("templates/template-001/2.0.0/package.zip"), zipCaptor.capture(), eq("application/zip"));
        MessageDigest mdPut = MessageDigest.getInstance("SHA-256");
        assertEquals(toHex(mdPut.digest(zipCaptor.getValue())), result.getChecksum());
    }

    @Test
    void testUploadTemplatePackageZipStaging_ReturnsKeyAndChecksum_NoVersionSave() throws Exception {
        Long templateId = 1L;
        byte[] zip = TemplatePackageZipFixture.minimalValidZip("template-001", "2.0.0");

        when(templateRepository.findByIdNotDeleted(templateId)).thenReturn(Optional.of(testTemplate));
        doNothing().when(objectStorageService).putObject(anyString(), any(), anyString());

        AdminService.PackageUploadResult result =
                adminService.uploadTemplatePackageZipStaging(templateId, "2.0.0", zip);

        assertEquals("templates/template-001/2.0.0/package.zip", result.getPackageObjectKey());
        ArgumentCaptor<byte[]> zipCaptor = ArgumentCaptor.forClass(byte[].class);
        verify(objectStorageService).putObject(eq("templates/template-001/2.0.0/package.zip"), zipCaptor.capture(), eq("application/zip"));
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        assertEquals(toHex(md.digest(zipCaptor.getValue())), result.getChecksum());
        verify(templateVersionRepository, never()).save(any(TemplateVersion.class));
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

    @Test
    void backfillMissingPackageObjectKeys_dryRun_wouldUpdateFromPackageUrl() {
        TemplateVersion v = new TemplateVersion();
        v.setId(99L);
        v.setVersion("1.0.0");
        v.setPackageObjectKey(null);
        v.setPackageUrl("https://oss.example.com/templates/tpl_a/1.0.0/package.zip");
        Template t = new Template();
        t.setId(7L);
        t.setCode("tpl_a");
        v.setTemplate(t);
        when(templateVersionRepository.findAll()).thenReturn(List.of(v));

        AdminService.PackageObjectKeyBackfillResult r =
                adminService.backfillMissingPackageObjectKeys(true, false);

        assertEquals(1, r.getExamined());
        assertEquals(1, r.getWouldUpdateCount());
        assertEquals(0, r.getUpdatedCount());
        assertEquals("WOULD_UPDATE", r.getItems().get(0).getOutcome());
        assertEquals("templates/tpl_a/1.0.0/package.zip", r.getItems().get(0).getDerivedPackageObjectKey());
        verify(templateVersionRepository, never()).save(any());
    }

    @Test
    void backfillMissingPackageObjectKeys_singleSegmentSkippedUnlessAllowed() {
        TemplateVersion v = new TemplateVersion();
        v.setId(100L);
        v.setVersion("1.0.0");
        v.setPackageObjectKey(null);
        v.setPackageUrl("https://example.com/package.zip");
        v.setTemplate(testTemplate);
        when(templateVersionRepository.findAll()).thenReturn(List.of(v));

        AdminService.PackageObjectKeyBackfillResult r =
                adminService.backfillMissingPackageObjectKeys(true, false);
        assertEquals("SKIPPED_SINGLE_SEGMENT_PATH", r.getItems().get(0).getOutcome());

        AdminService.PackageObjectKeyBackfillResult r2 =
                adminService.backfillMissingPackageObjectKeys(true, true);
        assertEquals("WOULD_UPDATE", r2.getItems().get(0).getOutcome());
    }

    @Test
    void getTemplateById_setsDesignerStrategyKeyFromTemplateTypeRouting() {
        Template t = new Template();
        t.setId(42L);
        t.setCode("tpl_v2");
        t.setName("N");
        t.setDesignerType("STYLE_PORTRAIT_V2");
        t.setContentJson("{}");
        t.setStatus("ACTIVE");
        t.setType("IMAGE");

        when(templateRepository.findByIdNotDeleted(42L)).thenReturn(Optional.of(t));

        TemplateType tt = new TemplateType();
        tt.setCode("STYLE_PORTRAIT_V2");
        tt.setStrategyKey("STYLE_PORTRAIT_V1");
        tt.setEnabled(true);
        when(templateTypeRepository.findByCodeAndNotDeleted("STYLE_PORTRAIT_V2")).thenReturn(Optional.of(tt));

        Template result = adminService.getTemplateById(42L);
        assertEquals("STYLE_PORTRAIT_V1", result.getDesignerStrategyKey());
    }

    @Test
    void getTemplateById_designerStrategyKeyNullWhenRoutingFails() {
        Template t = new Template();
        t.setId(43L);
        t.setCode("orphan");
        t.setName("N");
        t.setDesignerType("UNKNOWN_TYPE_XX");
        t.setContentJson("{}");
        t.setStatus("ACTIVE");
        t.setType("IMAGE");
        when(templateRepository.findByIdNotDeleted(43L)).thenReturn(Optional.of(t));
        when(templateTypeRepository.findByCodeAndNotDeleted("UNKNOWN_TYPE_XX")).thenReturn(Optional.empty());

        Template result = adminService.getTemplateById(43L);
        assertNull(result.getDesignerStrategyKey());
    }

    /** 分页列表 DTO 序列化后不得携带包 / 内容等敏感字段（与 {@link AdminTemplateListItemDto} 契约一致）。 */
    @Test
    void listItemDto_serializedJsonHasNoPackageOrContentSecrets() throws Exception {
        ObjectMapper om = new ObjectMapper();
        om.registerModule(new JavaTimeModule());
        om.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        AdminTemplateListItemDto row =
                AdminTemplateListItemDto.builder()
                        .id(1L)
                        .code("c")
                        .name("n")
                        .type("IMAGE")
                        .designerTypeName("Generic")
                        .status("ACTIVE")
                        .coverUrl("https://cdn/cover.png")
                        .createdByName("ops")
                        .createdAt(LocalDateTime.of(2025, 1, 1, 0, 0))
                        .updatedAt(LocalDateTime.of(2025, 1, 2, 0, 0))
                        .activeVersion(new AdminTemplateActiveVersionDto("1.0.0", "deadbeef"))
                        .deletedAt(null)
                        .build();
        String json = om.writeValueAsString(row);
        assertFalse(json.contains("packageObjectKey"), json);
        assertFalse(json.contains("packageUrl"), json);
        assertFalse(json.contains("contentJson"), json);
        assertFalse(json.contains("manifestJson"), json);
    }
}
