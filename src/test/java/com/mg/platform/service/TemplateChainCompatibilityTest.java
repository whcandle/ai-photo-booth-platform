package com.mg.platform.service;

import com.mg.platform.common.util.JwtUtil;
import com.mg.platform.domain.Activity;
import com.mg.platform.domain.ActivityTemplate;
import com.mg.platform.domain.Device;
import com.mg.platform.domain.DeviceActivityAssignment;
import com.mg.platform.domain.Merchant;
import com.mg.platform.domain.Template;
import com.mg.platform.domain.TemplateType;
import com.mg.platform.domain.TemplateVersion;
import com.mg.platform.repo.ActivityRepository;
import com.mg.platform.repo.ActivityTemplateRepository;
import com.mg.platform.repo.DeviceActivityAssignmentRepository;
import com.mg.platform.repo.DeviceRepository;
import com.mg.platform.repo.TemplateRepository;
import com.mg.platform.repo.TemplateTypeRepository;
import com.mg.platform.repo.TemplateVersionRepository;
import com.mg.platform.security.MerchantApiAuthorizationHelper;
import com.mg.platform.storage.ObjectStorageService;
import com.mg.platform.testsupport.TemplatePackageZipFixture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TemplateChainCompatibilityTest {

    @Mock private TemplateRepository templateRepository;
    @Mock private TemplateVersionRepository templateVersionRepository;
    @Mock private ActivityTemplateRepository activityTemplateRepository;
    @Mock private ActivityRepository activityRepository;
    @Mock private DeviceRepository deviceRepository;
    @Mock private DeviceActivityAssignmentRepository assignmentRepository;
    @Mock private MerchantApiAuthorizationHelper merchantApiAuthorizationHelper;
    @Mock private JwtUtil jwtUtil;
    @Mock private TemplateTypeRepository templateTypeRepository;
    @Mock private ObjectStorageService objectStorageService;

    private AdminService adminService;
    @InjectMocks private MerchantService merchantService;
    @InjectMocks private DeviceService deviceService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(deviceService, "jwtExpiration", 3600000L);
        ReflectionTestUtils.setField(deviceService, "templateSignExpireMinutes", 10);
        TemplateTypeRoutingService routing = new TemplateTypeRoutingService(templateTypeRepository);
        adminService = new AdminService(
                templateRepository,
                templateVersionRepository,
                activityTemplateRepository,
                routing,
                templateTypeRepository,
                objectStorageService
        );
        ReflectionTestUtils.setField(adminService, "adminPackageUrlSignExpireMinutes", 10080);

        lenient()
                .when(objectStorageService.getObject(anyString()))
                .thenAnswer(
                        inv -> {
                            String k = inv.getArgument(0);
                            String code;
                            if (k.contains("tpl_chain_new")) {
                                code = "tpl_chain_new";
                            } else if (k.contains("tpl_chain_style")) {
                                code = "tpl_chain_style";
                            } else if (k.contains("tpl_chain")) {
                                code = "tpl_chain";
                            } else {
                                code = "template-001";
                            }
                            return TemplatePackageZipFixture.minimalValidZip(code, "1.0.0");
                        });

        lenient()
                .when(objectStorageService.signGetUrl(anyString(), any(Duration.class)))
                .thenAnswer(inv -> "https://signed.test/" + inv.getArgument(0));

        List<String> allowed = List.of(
                "GENERIC_V1",
                "ID_PHOTO_V1",
                "STYLE_PORTRAIT_V1",
                AdminService.NEW_DESIGNER_TYPE
        );
        when(templateTypeRepository.findEnabledCodesOrdered()).thenReturn(allowed);
        for (String code : allowed) {
            lenient().when(templateTypeRepository.findByCodeAndNotDeleted(code))
                    .thenReturn(Optional.of(enabledDictionaryRow(code)));
        }
    }

    private static TemplateType enabledDictionaryRow(String code) {
        TemplateType t = new TemplateType();
        t.setCode(code);
        t.setEnabled(true);
        t.setName(code);
        t.setSortOrder(0);
        return t;
    }

    @Test
    void testCreatePublishBindAndDevicePull_Compatibility() {
        Merchant merchant = new Merchant();
        merchant.setId(101L);

        Activity activity = new Activity();
        activity.setId(201L);
        activity.setMerchant(merchant);
        activity.setStatus("ACTIVE");

        Device device = new Device();
        device.setId(301L);
        device.setMerchant(merchant);
        device.setStatus("ACTIVE");

        AdminService.CreateTemplateRequest createTemplateRequest = new AdminService.CreateTemplateRequest();
        createTemplateRequest.setCode("tpl_chain");
        createTemplateRequest.setName("tpl");
        createTemplateRequest.setDescription("desc");
        createTemplateRequest.setType("IMAGE");
        createTemplateRequest.setDesignerType("ID_PHOTO_V1");
        createTemplateRequest.setContentJson("{\"k\":1}");
        createTemplateRequest.setCoverUrl("https://example.com/cover.jpg");

        when(templateRepository.save(any(Template.class))).thenAnswer(invocation -> {
            Template t = invocation.getArgument(0);
            if (t.getId() == null) {
                t.setId(1L);
            }
            return t;
        });

        Template createdTemplate = adminService.createTemplate(createTemplateRequest);
        assertEquals("ID_PHOTO_V1", createdTemplate.getDesignerType());

        AdminService.CreateVersionRequest createVersionRequest = new AdminService.CreateVersionRequest();
        createVersionRequest.setVersion("1.0.0");
        createVersionRequest.setPackageUrl("https://example.com/templates/tpl_chain/1.0.0/package.zip");
        createVersionRequest.setPackageObjectKey("templates/tpl_chain/1.0.0/package.zip");
        createVersionRequest.setChecksum(null);
        createVersionRequest.setManifestJson("{\"manifestVersion\":1}");

        when(templateRepository.findByIdNotDeleted(createdTemplate.getId())).thenReturn(Optional.of(createdTemplate));
        when(templateVersionRepository.save(any(TemplateVersion.class))).thenAnswer(invocation -> {
            TemplateVersion tv = invocation.getArgument(0);
            if (tv.getId() == null) {
                tv.setId(11L);
            }
            return tv;
        });

        TemplateVersion createdVersion = adminService.createTemplateVersion(createdTemplate.getId(), createVersionRequest);
        assertNotNull(createdVersion);

        doNothing().when(merchantApiAuthorizationHelper).assertAdminOrSameMerchant(merchant.getId());
        when(activityRepository.findById(activity.getId())).thenReturn(Optional.of(activity));
        when(templateVersionRepository.findById(createdVersion.getId())).thenReturn(Optional.of(createdVersion));

        merchantService.bindTemplateVersionsToActivity(activity.getId(), List.of(createdVersion.getId()));

        ActivityTemplate at = new ActivityTemplate();
        at.setActivity(activity);
        at.setTemplate(createdTemplate);
        at.setTemplateVersion(createdVersion);
        at.setIsEnabled(true);

        DeviceActivityAssignment assignment = new DeviceActivityAssignment();
        assignment.setDevice(device);
        assignment.setActivity(activity);
        assignment.setStatus("ACTIVE");

        when(deviceRepository.existsById(device.getId())).thenReturn(true);
        when(assignmentRepository.findByDeviceIdAndStatus(device.getId(), "ACTIVE")).thenReturn(List.of(assignment));
        when(activityTemplateRepository.findByActivityId(activity.getId())).thenReturn(List.of(at));

        // 回归：designerType 仅为模板元数据；有 package_url 时 downloadUrl 保持老版本持久 URL 可访问
        List<DeviceService.TemplateInfo> templates = deviceService.getActivityTemplates(device.getId(), activity.getId());
        assertFalse(templates.isEmpty());
        DeviceService.TemplateInfo info = templates.get(0);
        assertEquals("tpl_chain", info.getTemplateCode());
        assertEquals("1.0.0", info.getVersionSemver());
        assertEquals("https://example.com/templates/tpl_chain/1.0.0/package.zip", info.getDownloadUrl());
        assertEquals("templates/tpl_chain/1.0.0/package.zip", info.getPackageObjectKey());
    }

    /** Phase 5：NEW_DESIGNER_TYPE 模板走同一发布/绑定/设备拉取主链路，package 字段行为与既有类型一致。 */
    @Test
    void testCreatePublishBindAndDevicePull_NewDesignerType_Compatibility() {
        Merchant merchant = new Merchant();
        merchant.setId(101L);

        Activity activity = new Activity();
        activity.setId(201L);
        activity.setMerchant(merchant);
        activity.setStatus("ACTIVE");

        Device device = new Device();
        device.setId(301L);
        device.setMerchant(merchant);
        device.setStatus("ACTIVE");

        AdminService.CreateTemplateRequest createTemplateRequest = new AdminService.CreateTemplateRequest();
        createTemplateRequest.setCode("tpl_chain_new");
        createTemplateRequest.setName("tpl");
        createTemplateRequest.setDescription("desc");
        createTemplateRequest.setType("IMAGE");
        createTemplateRequest.setDesignerType(AdminService.NEW_DESIGNER_TYPE);
        createTemplateRequest.setContentJson("{\"k\":1}");
        createTemplateRequest.setCoverUrl("https://example.com/cover.jpg");

        when(templateRepository.save(any(Template.class))).thenAnswer(invocation -> {
            Template t = invocation.getArgument(0);
            if (t.getId() == null) {
                t.setId(2L);
            }
            return t;
        });

        Template createdTemplate = adminService.createTemplate(createTemplateRequest);
        assertEquals(AdminService.NEW_DESIGNER_TYPE, createdTemplate.getDesignerType());

        AdminService.CreateVersionRequest createVersionRequest = new AdminService.CreateVersionRequest();
        createVersionRequest.setVersion("1.0.0");
        createVersionRequest.setPackageUrl("https://example.com/templates/tpl_chain_new/1.0.0/package.zip");
        createVersionRequest.setPackageObjectKey("templates/tpl_chain_new/1.0.0/package.zip");
        createVersionRequest.setChecksum(null);
        createVersionRequest.setManifestJson("{\"manifestVersion\":1}");

        when(templateRepository.findByIdNotDeleted(createdTemplate.getId())).thenReturn(Optional.of(createdTemplate));
        when(templateVersionRepository.save(any(TemplateVersion.class))).thenAnswer(invocation -> {
            TemplateVersion tv = invocation.getArgument(0);
            if (tv.getId() == null) {
                tv.setId(12L);
            }
            return tv;
        });

        TemplateVersion createdVersion = adminService.createTemplateVersion(createdTemplate.getId(), createVersionRequest);
        assertNotNull(createdVersion);

        doNothing().when(merchantApiAuthorizationHelper).assertAdminOrSameMerchant(merchant.getId());
        when(activityRepository.findById(activity.getId())).thenReturn(Optional.of(activity));
        when(templateVersionRepository.findById(createdVersion.getId())).thenReturn(Optional.of(createdVersion));

        merchantService.bindTemplateVersionsToActivity(activity.getId(), List.of(createdVersion.getId()));

        ActivityTemplate at = new ActivityTemplate();
        at.setActivity(activity);
        at.setTemplate(createdTemplate);
        at.setTemplateVersion(createdVersion);
        at.setIsEnabled(true);

        DeviceActivityAssignment assignment = new DeviceActivityAssignment();
        assignment.setDevice(device);
        assignment.setActivity(activity);
        assignment.setStatus("ACTIVE");

        when(deviceRepository.existsById(device.getId())).thenReturn(true);
        when(assignmentRepository.findByDeviceIdAndStatus(device.getId(), "ACTIVE")).thenReturn(List.of(assignment));
        when(activityTemplateRepository.findByActivityId(activity.getId())).thenReturn(List.of(at));

        List<DeviceService.TemplateInfo> templates = deviceService.getActivityTemplates(device.getId(), activity.getId());
        assertFalse(templates.isEmpty());
        DeviceService.TemplateInfo info = templates.get(0);
        assertEquals("tpl_chain_new", info.getTemplateCode());
        assertEquals("1.0.0", info.getVersionSemver());
        assertEquals("https://example.com/templates/tpl_chain_new/1.0.0/package.zip", info.getDownloadUrl());
        assertEquals("templates/tpl_chain_new/1.0.0/package.zip", info.getPackageObjectKey());
    }

    /** 策略化后：STYLE_PORTRAIT_V1 与 ID/NEW 相同，创建→版本→绑定→设备拉取主链路。 */
    @Test
    void testCreatePublishBindAndDevicePull_StylePortraitV1_Compatibility() {
        Merchant merchant = new Merchant();
        merchant.setId(101L);

        Activity activity = new Activity();
        activity.setId(201L);
        activity.setMerchant(merchant);
        activity.setStatus("ACTIVE");

        Device device = new Device();
        device.setId(301L);
        device.setMerchant(merchant);
        device.setStatus("ACTIVE");

        AdminService.CreateTemplateRequest createTemplateRequest = new AdminService.CreateTemplateRequest();
        createTemplateRequest.setCode("tpl_chain_style");
        createTemplateRequest.setName("tpl");
        createTemplateRequest.setDescription("desc");
        createTemplateRequest.setType("IMAGE");
        createTemplateRequest.setDesignerType("STYLE_PORTRAIT_V1");
        createTemplateRequest.setContentJson("{\"k\":1}");
        createTemplateRequest.setCoverUrl("https://example.com/cover.jpg");

        when(templateRepository.save(any(Template.class))).thenAnswer(invocation -> {
            Template t = invocation.getArgument(0);
            if (t.getId() == null) {
                t.setId(3L);
            }
            return t;
        });

        Template createdTemplate = adminService.createTemplate(createTemplateRequest);
        assertEquals("STYLE_PORTRAIT_V1", createdTemplate.getDesignerType());

        AdminService.CreateVersionRequest createVersionRequest = new AdminService.CreateVersionRequest();
        createVersionRequest.setVersion("1.0.0");
        createVersionRequest.setPackageUrl("https://example.com/templates/tpl_chain_style/1.0.0/package.zip");
        createVersionRequest.setPackageObjectKey("templates/tpl_chain_style/1.0.0/package.zip");
        createVersionRequest.setChecksum(null);
        createVersionRequest.setManifestJson("{\"manifestVersion\":1}");

        when(templateRepository.findByIdNotDeleted(createdTemplate.getId())).thenReturn(Optional.of(createdTemplate));
        when(templateVersionRepository.save(any(TemplateVersion.class))).thenAnswer(invocation -> {
            TemplateVersion tv = invocation.getArgument(0);
            if (tv.getId() == null) {
                tv.setId(13L);
            }
            return tv;
        });

        TemplateVersion createdVersion = adminService.createTemplateVersion(createdTemplate.getId(), createVersionRequest);
        assertNotNull(createdVersion);

        doNothing().when(merchantApiAuthorizationHelper).assertAdminOrSameMerchant(merchant.getId());
        when(activityRepository.findById(activity.getId())).thenReturn(Optional.of(activity));
        when(templateVersionRepository.findById(createdVersion.getId())).thenReturn(Optional.of(createdVersion));

        merchantService.bindTemplateVersionsToActivity(activity.getId(), List.of(createdVersion.getId()));

        ActivityTemplate at = new ActivityTemplate();
        at.setActivity(activity);
        at.setTemplate(createdTemplate);
        at.setTemplateVersion(createdVersion);
        at.setIsEnabled(true);

        DeviceActivityAssignment assignment = new DeviceActivityAssignment();
        assignment.setDevice(device);
        assignment.setActivity(activity);
        assignment.setStatus("ACTIVE");

        when(deviceRepository.existsById(device.getId())).thenReturn(true);
        when(assignmentRepository.findByDeviceIdAndStatus(device.getId(), "ACTIVE")).thenReturn(List.of(assignment));
        when(activityTemplateRepository.findByActivityId(activity.getId())).thenReturn(List.of(at));

        List<DeviceService.TemplateInfo> templates = deviceService.getActivityTemplates(device.getId(), activity.getId());
        assertFalse(templates.isEmpty());
        DeviceService.TemplateInfo info = templates.get(0);
        assertEquals("tpl_chain_style", info.getTemplateCode());
        assertEquals("1.0.0", info.getVersionSemver());
        assertEquals("https://example.com/templates/tpl_chain_style/1.0.0/package.zip", info.getDownloadUrl());
        assertEquals("templates/tpl_chain_style/1.0.0/package.zip", info.getPackageObjectKey());
    }
}

