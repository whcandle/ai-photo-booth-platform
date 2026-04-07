package com.mg.platform.service;

import com.mg.platform.domain.*;
import com.mg.platform.repo.*;
import com.mg.platform.common.util.JwtUtil;
import com.mg.platform.storage.ObjectStorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DeviceServiceTest {

    @Mock
    private DeviceRepository deviceRepository;

    @Mock
    private DeviceActivityAssignmentRepository assignmentRepository;

    @Mock
    private ActivityRepository activityRepository;

    @Mock
    private ActivityTemplateRepository activityTemplateRepository;

    @Mock
    private TemplateRepository templateRepository;

    @Mock
    private TemplateVersionRepository templateVersionRepository;

    @Mock
    private JwtUtil jwtUtil;

    @Mock
    private ObjectStorageService objectStorageService;

    @InjectMocks
    private DeviceService deviceService;

    private Device testDevice;
    private Merchant testMerchant;
    private Activity testActivity;
    private Template testTemplate;
    private TemplateVersion testTemplateVersion;
    private ActivityTemplate testActivityTemplate;
    private DeviceActivityAssignment testAssignment;

    @BeforeEach
    void setUp() {
        // 设置 jwtExpiration
        ReflectionTestUtils.setField(deviceService, "jwtExpiration", 3600000L);
        ReflectionTestUtils.setField(deviceService, "templateSignExpireMinutes", 10);

        // 创建测试数据
        testMerchant = new Merchant();
        testMerchant.setId(1L);
        testMerchant.setCode("TEST001");
        testMerchant.setName("Test Merchant");
        testMerchant.setStatus("ACTIVE");

        testDevice = new Device();
        testDevice.setId(1L);
        testDevice.setMerchant(testMerchant);
        testDevice.setDeviceCode("DEVICE001");
        testDevice.setStatus("ACTIVE");

        testActivity = new Activity();
        testActivity.setId(1L);
        testActivity.setMerchant(testMerchant);
        testActivity.setName("Test Activity");
        testActivity.setStatus("ACTIVE");
        testActivity.setStartAt(LocalDateTime.now().minusDays(1));
        testActivity.setEndAt(LocalDateTime.now().plusDays(1));

        testTemplate = new Template();
        testTemplate.setId(1L);
        testTemplate.setCode("template-001");
        testTemplate.setName("Test Template");
        testTemplate.setStatus("ACTIVE");
        testTemplate.setCoverUrl("https://example.com/cover.jpg");
        testTemplate.setCreatedAt(LocalDateTime.now().minusDays(1));
        testTemplate.setUpdatedAt(LocalDateTime.now());

        testTemplateVersion = new TemplateVersion();
        testTemplateVersion.setId(1L);
        testTemplateVersion.setTemplate(testTemplate);
        testTemplateVersion.setVersion("1.0.0");
        testTemplateVersion.setPackageUrl("https://example.com/package.zip");
        testTemplateVersion.setPackageObjectKey("templates/template-001/1.0.0/package.zip");
        testTemplateVersion.setChecksum("a1b2c3d4e5f6g7h8i9j0k1l2m3n4o5p6q7r8s9t0");
        testTemplateVersion.setStatus("ACTIVE");
        testTemplateVersion.setCreatedAt(LocalDateTime.now().minusDays(1));
        testTemplateVersion.setUpdatedAt(LocalDateTime.now());

        testActivityTemplate = new ActivityTemplate();
        testActivityTemplate.setId(1L);
        testActivityTemplate.setActivity(testActivity);
        testActivityTemplate.setTemplate(testTemplate);
        testActivityTemplate.setTemplateVersion(testTemplateVersion);
        testActivityTemplate.setIsEnabled(true);
        testActivityTemplate.setCreatedAt(LocalDateTime.now());
        testActivityTemplate.setUpdatedAt(LocalDateTime.now());

        testAssignment = new DeviceActivityAssignment();
        testAssignment.setId(1L);
        testAssignment.setDevice(testDevice);
        testAssignment.setActivity(testActivity);
        testAssignment.setStatus("ACTIVE");
    }

    /**
     * Phase 5：模板根 designerType 为 NEW_DESIGNER_TYPE 时，设备侧仍只依赖 package 字段；normalize 行为不变。
     */
    @Test
    void testGetActivityTemplates_NewDesignerTypeOnTemplate_PackageFieldsUnchanged() {
        testTemplate.setDesignerType(AdminService.NEW_DESIGNER_TYPE);

        Long deviceId = 1L;
        Long activityId = 1L;

        when(deviceRepository.existsById(deviceId)).thenReturn(true);
        when(assignmentRepository.findByDeviceIdAndStatus(deviceId, "ACTIVE"))
                .thenReturn(List.of(testAssignment));
        when(activityTemplateRepository.findByActivityId(activityId))
                .thenReturn(List.of(testActivityTemplate));

        List<DeviceService.TemplateInfo> result = deviceService.getActivityTemplates(deviceId, activityId);

        assertEquals(1, result.size());
        DeviceService.TemplateInfo templateInfo = result.get(0);
        assertEquals(testTemplateVersion.getPackageUrl(), templateInfo.getDownloadUrl());
        assertEquals(testTemplateVersion.getPackageObjectKey(), templateInfo.getPackageObjectKey());
        assertEquals("templates/template-001/1.0.0/package.zip", templateInfo.getPackageObjectKey());
        verify(objectStorageService, never()).signGetUrl(any(), any());
    }

    @Test
    void testGetActivityTemplates_WithPackageObjectKey_Success() {
        // Given
        Long deviceId = 1L;
        Long activityId = 1L;

        when(deviceRepository.existsById(deviceId)).thenReturn(true);
        when(assignmentRepository.findByDeviceIdAndStatus(deviceId, "ACTIVE"))
                .thenReturn(List.of(testAssignment));
        when(activityTemplateRepository.findByActivityId(activityId))
                .thenReturn(List.of(testActivityTemplate));

        // When
        List<DeviceService.TemplateInfo> result = deviceService.getActivityTemplates(deviceId, activityId);

        // Then
        assertNotNull(result);
        assertEquals(1, result.size());

        DeviceService.TemplateInfo templateInfo = result.get(0);
        
        // 验证所有必需字段都存在
        assertEquals(testTemplate.getId(), templateInfo.getTemplateId());
        assertEquals(testTemplate.getCode(), templateInfo.getTemplateCode());
        assertEquals(testTemplate.getName(), templateInfo.getName());
        assertEquals(testTemplate.getCoverUrl(), templateInfo.getCoverUrl());
        assertEquals(testTemplateVersion.getVersion(), templateInfo.getVersion());
        assertEquals(testTemplateVersion.getVersion(), templateInfo.getVersionSemver());
        assertEquals(testTemplateVersion.getPackageUrl(), templateInfo.getDownloadUrl());
        assertEquals(testTemplateVersion.getChecksum(), templateInfo.getChecksumSha256());
        assertEquals(testTemplateVersion.getPackageObjectKey(), templateInfo.getPackageObjectKey()); // 关键验证
        assertEquals(testActivityTemplate.getIsEnabled(), templateInfo.getEnabled());
        assertNotNull(templateInfo.getUpdatedAt());

        verify(objectStorageService, never()).signGetUrl(any(), any());

        // 验证 repository 方法被调用
        verify(deviceRepository, times(1)).existsById(deviceId);
        verify(assignmentRepository, times(1)).findByDeviceIdAndStatus(deviceId, "ACTIVE");
        verify(activityTemplateRepository, times(1)).findByActivityId(activityId);
    }

    @Test
    void testGetActivityTemplates_WithNullPackageObjectKey_Success() {
        // Given: packageObjectKey 为 null
        testTemplateVersion.setPackageObjectKey(null);

        Long deviceId = 1L;
        Long activityId = 1L;

        when(deviceRepository.existsById(deviceId)).thenReturn(true);
        when(assignmentRepository.findByDeviceIdAndStatus(deviceId, "ACTIVE"))
                .thenReturn(List.of(testAssignment));
        when(activityTemplateRepository.findByActivityId(activityId))
                .thenReturn(List.of(testActivityTemplate));

        // When
        List<DeviceService.TemplateInfo> result = deviceService.getActivityTemplates(deviceId, activityId);

        // Then
        assertNotNull(result);
        assertEquals(1, result.size());

        DeviceService.TemplateInfo templateInfo = result.get(0);
        assertEquals("package.zip", templateInfo.getPackageObjectKey()); // 兼容逻辑：从 package_url 派生 key
        assertEquals(testTemplateVersion.getPackageUrl(), templateInfo.getDownloadUrl()); // 无 object key 字段时用持久化 URL
        assertNotNull(templateInfo.getChecksumSha256());
        verify(objectStorageService, never()).signGetUrl(any(), any());
    }

    @Test
    void testGetActivityTemplates_BlankPackageUrl_UsesSignedDownloadUrl() {
        testTemplateVersion.setPackageUrl("   ");
        testTemplateVersion.setPackageObjectKey("templates/template-001/1.0.0/package.zip");

        when(objectStorageService.signGetUrl(
                        eq("templates/template-001/1.0.0/package.zip"), eq(Duration.ofMinutes(10))))
                .thenReturn("https://signed.example/presigned");

        Long deviceId = 1L;
        Long activityId = 1L;
        when(deviceRepository.existsById(deviceId)).thenReturn(true);
        when(assignmentRepository.findByDeviceIdAndStatus(deviceId, "ACTIVE"))
                .thenReturn(List.of(testAssignment));
        when(activityTemplateRepository.findByActivityId(activityId))
                .thenReturn(List.of(testActivityTemplate));

        List<DeviceService.TemplateInfo> result = deviceService.getActivityTemplates(deviceId, activityId);

        assertEquals(1, result.size());
        assertEquals("https://signed.example/presigned", result.get(0).getDownloadUrl());
        verify(objectStorageService)
                .signGetUrl(eq("templates/template-001/1.0.0/package.zip"), eq(Duration.ofMinutes(10)));
    }

    @Test
    void testGetActivityTemplates_DeviceNotFound_ThrowsException() {
        // Given
        Long deviceId = 999L;
        Long activityId = 1L;

        when(deviceRepository.existsById(deviceId)).thenReturn(false);

        // When & Then
        RuntimeException exception = assertThrows(RuntimeException.class, () -> {
            deviceService.getActivityTemplates(deviceId, activityId);
        });

        assertEquals("Device not found", exception.getMessage());
    }

    @Test
    void testGetActivityTemplates_NoAccess_ThrowsException() {
        // Given: 设备没有访问权限
        Long deviceId = 1L;
        Long activityId = 1L;

        when(deviceRepository.existsById(deviceId)).thenReturn(true);
        when(assignmentRepository.findByDeviceIdAndStatus(deviceId, "ACTIVE"))
                .thenReturn(List.of()); // 空列表，表示没有权限

        // When & Then
        RuntimeException exception = assertThrows(RuntimeException.class, () -> {
            deviceService.getActivityTemplates(deviceId, activityId);
        });

        assertEquals("Device does not have access to this activity", exception.getMessage());
    }

    @Test
    void testGetActivityTemplates_TemplateCodeMissing_ThrowsException() {
        // Given: Template.code 为空
        testTemplate.setCode(null);

        Long deviceId = 1L;
        Long activityId = 1L;

        when(deviceRepository.existsById(deviceId)).thenReturn(true);
        when(assignmentRepository.findByDeviceIdAndStatus(deviceId, "ACTIVE"))
                .thenReturn(List.of(testAssignment));
        when(activityTemplateRepository.findByActivityId(activityId))
                .thenReturn(List.of(testActivityTemplate));

        // When & Then
        RuntimeException exception = assertThrows(RuntimeException.class, () -> {
            deviceService.getActivityTemplates(deviceId, activityId);
        });

        assertTrue(exception.getMessage().contains("Template.code is required"));
        assertTrue(exception.getMessage().contains(String.valueOf(testTemplate.getId())));
    }

    @Test
    void testGetActivityTemplates_MultipleTemplates_AllHavePackageObjectKey() {
        // Given: 多个模板
        Template template2 = new Template();
        template2.setId(2L);
        template2.setCode("template-002");
        template2.setName("Test Template 2");
        template2.setStatus("ACTIVE");

        TemplateVersion version2 = new TemplateVersion();
        version2.setId(2L);
        version2.setTemplate(template2);
        version2.setVersion("2.0.0");
        version2.setPackageUrl("https://example.com/package2.zip");
        version2.setPackageObjectKey("templates/template-002/2.0.0/package.zip");
        version2.setChecksum("b2c3d4e5f6g7h8i9j0k1l2m3n4o5p6q7r8s9t0u1");
        version2.setStatus("ACTIVE");

        ActivityTemplate activityTemplate2 = new ActivityTemplate();
        activityTemplate2.setId(2L);
        activityTemplate2.setActivity(testActivity);
        activityTemplate2.setTemplate(template2);
        activityTemplate2.setTemplateVersion(version2);
        activityTemplate2.setIsEnabled(true);

        Long deviceId = 1L;
        Long activityId = 1L;

        when(deviceRepository.existsById(deviceId)).thenReturn(true);
        when(assignmentRepository.findByDeviceIdAndStatus(deviceId, "ACTIVE"))
                .thenReturn(List.of(testAssignment));
        when(activityTemplateRepository.findByActivityId(activityId))
                .thenReturn(List.of(testActivityTemplate, activityTemplate2));

        // When
        List<DeviceService.TemplateInfo> result = deviceService.getActivityTemplates(deviceId, activityId);

        // Then
        assertNotNull(result);
        assertEquals(2, result.size());

        // 验证第一个模板
        DeviceService.TemplateInfo info1 = result.get(0);
        assertEquals("templates/template-001/1.0.0/package.zip", info1.getPackageObjectKey());

        // 验证第二个模板
        DeviceService.TemplateInfo info2 = result.get(1);
        assertEquals("templates/template-002/2.0.0/package.zip", info2.getPackageObjectKey());
    }

    @Test
    void testGetActivityTemplates_PackageObjectKeyUrl_NormalizedToPath() {
        // Given: packageObjectKey 是完整 URL，应归一化为对象路径
        testTemplateVersion.setPackageObjectKey("https://oss.example.com/templates/template-001/1.0.0/package.zip");

        Long deviceId = 1L;
        Long activityId = 1L;
        when(deviceRepository.existsById(deviceId)).thenReturn(true);
        when(assignmentRepository.findByDeviceIdAndStatus(deviceId, "ACTIVE"))
                .thenReturn(List.of(testAssignment));
        when(activityTemplateRepository.findByActivityId(activityId))
                .thenReturn(List.of(testActivityTemplate));

        // When
        List<DeviceService.TemplateInfo> result = deviceService.getActivityTemplates(deviceId, activityId);

        // Then
        assertEquals("templates/template-001/1.0.0/package.zip", result.get(0).getPackageObjectKey());
        assertEquals(testTemplateVersion.getPackageUrl(), result.get(0).getDownloadUrl());
        verify(objectStorageService, never()).signGetUrl(any(), any());
    }

    @Test
    void testGetActivityTemplates_PackageObjectKeyNull_DeriveFromDownloadUrl() {
        // Given: packageObjectKey 为空时，从 packageUrl 推导对象路径
        testTemplateVersion.setPackageObjectKey(null);
        testTemplateVersion.setPackageUrl("https://oss.example.com/templates/template-001/1.0.0/package.zip");

        Long deviceId = 1L;
        Long activityId = 1L;
        when(deviceRepository.existsById(deviceId)).thenReturn(true);
        when(assignmentRepository.findByDeviceIdAndStatus(deviceId, "ACTIVE"))
                .thenReturn(List.of(testAssignment));
        when(activityTemplateRepository.findByActivityId(activityId))
                .thenReturn(List.of(testActivityTemplate));

        // When
        List<DeviceService.TemplateInfo> result = deviceService.getActivityTemplates(deviceId, activityId);

        // Then
        assertEquals("templates/template-001/1.0.0/package.zip", result.get(0).getPackageObjectKey());
        verify(objectStorageService, never()).signGetUrl(any(), any());
    }

    @Test
    void testGetActivityTemplates_PackageObjectKey_UnusableUrl_FallsBackToPackageUrlForKey() {
        testTemplateVersion.setPackageObjectKey("https://[invalid-host");
        testTemplateVersion.setPackageUrl("https://oss.example.com/templates/tpl/1/pkg.zip");

        Long deviceId = 1L;
        Long activityId = 1L;
        when(deviceRepository.existsById(deviceId)).thenReturn(true);
        when(assignmentRepository.findByDeviceIdAndStatus(deviceId, "ACTIVE"))
                .thenReturn(List.of(testAssignment));
        when(activityTemplateRepository.findByActivityId(activityId))
                .thenReturn(List.of(testActivityTemplate));

        List<DeviceService.TemplateInfo> result = deviceService.getActivityTemplates(deviceId, activityId);

        assertEquals("templates/tpl/1/pkg.zip", result.get(0).getPackageObjectKey());
        assertEquals("https://oss.example.com/templates/tpl/1/pkg.zip", result.get(0).getDownloadUrl());
        verify(objectStorageService, never()).signGetUrl(any(), any());
    }

    @Test
    void testGetActivityTemplates_PackageObjectKey_UnusableUrl_NoFallback_NullKey() {
        testTemplateVersion.setPackageObjectKey("https://[invalid-host");
        testTemplateVersion.setPackageUrl(null);

        Long deviceId = 1L;
        Long activityId = 1L;
        when(deviceRepository.existsById(deviceId)).thenReturn(true);
        when(assignmentRepository.findByDeviceIdAndStatus(deviceId, "ACTIVE"))
                .thenReturn(List.of(testAssignment));
        when(activityTemplateRepository.findByActivityId(activityId))
                .thenReturn(List.of(testActivityTemplate));

        List<DeviceService.TemplateInfo> result = deviceService.getActivityTemplates(deviceId, activityId);

        assertNull(result.get(0).getPackageObjectKey());
        verify(objectStorageService, never()).signGetUrl(any(), any());
    }
}
