package com.mg.platform.service;

import com.mg.platform.domain.Activity;
import com.mg.platform.domain.ActivityTemplate;
import com.mg.platform.domain.Merchant;
import com.mg.platform.domain.Template;
import com.mg.platform.domain.TemplateVersion;
import com.mg.platform.repo.ActivityRepository;
import com.mg.platform.repo.ActivityTemplateRepository;
import com.mg.platform.repo.DeviceActivityAssignmentRepository;
import com.mg.platform.repo.DeviceRepository;
import com.mg.platform.repo.TemplateVersionRepository;
import com.mg.platform.security.MerchantApiAuthorizationHelper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MerchantServiceTemplateDtoTest {

    @Mock private ActivityRepository activityRepository;
    @Mock private ActivityTemplateRepository activityTemplateRepository;
    @Mock private DeviceRepository deviceRepository;
    @Mock private DeviceActivityAssignmentRepository assignmentRepository;
    @Mock private TemplateVersionRepository templateVersionRepository;
    @Mock private MerchantApiAuthorizationHelper merchantApiAuthorizationHelper;

    @InjectMocks private MerchantService merchantService;

    private Template template;
    private TemplateVersion templateVersion;
    private Activity activity;

    @BeforeEach
    void setUp() {
        template = new Template();
        template.setId(1L);
        template.setName("tpl");
        template.setCoverUrl("cover");
        template.setStatus("ACTIVE");
        template.setDesignerType("ID_PHOTO_V1");

        templateVersion = new TemplateVersion();
        templateVersion.setId(2L);
        templateVersion.setTemplate(template);
        templateVersion.setVersion("1.0.0");
        templateVersion.setStatus("ACTIVE");

        Merchant merchant = new Merchant();
        merchant.setId(10L);
        activity = new Activity();
        activity.setId(100L);
        activity.setMerchant(merchant);
    }

    @Test
    void testGetAvailableTemplateVersions_IncludesDesignerType() {
        doNothing().when(merchantApiAuthorizationHelper).assertAdminOrMerchantWithAssignment();
        when(templateVersionRepository.findAll()).thenReturn(List.of(templateVersion));

        List<MerchantService.TemplateVersionInfo> result = merchantService.getAvailableTemplateVersions();
        assertEquals(1, result.size());
        assertEquals("ID_PHOTO_V1", result.get(0).getDesignerType());
    }

    @Test
    void testGetActivityBoundTemplateVersions_IncludesDesignerType() {
        doNothing().when(merchantApiAuthorizationHelper).assertAdminOrOwnsActivity(activity.getId());
        when(activityRepository.findById(activity.getId())).thenReturn(Optional.of(activity));

        ActivityTemplate at = new ActivityTemplate();
        at.setActivity(activity);
        at.setTemplate(template);
        at.setTemplateVersion(templateVersion);
        at.setSortOrder(0);
        at.setIsEnabled(true);
        when(activityTemplateRepository.findByActivityIdAndIsEnabledTrueWithDetails(activity.getId()))
                .thenReturn(List.of(at));

        List<MerchantService.ActivityBoundTemplateVersionDto> result =
                merchantService.getActivityBoundTemplateVersions(activity.getId());

        assertEquals(1, result.size());
        assertEquals("ID_PHOTO_V1", result.get(0).getDesignerType());
    }

    @Test
    void testGetAvailableTemplateVersions_PassesThroughNewDesignerType() {
        template.setDesignerType(AdminService.NEW_DESIGNER_TYPE);
        doNothing().when(merchantApiAuthorizationHelper).assertAdminOrMerchantWithAssignment();
        when(templateVersionRepository.findAll()).thenReturn(List.of(templateVersion));

        List<MerchantService.TemplateVersionInfo> result = merchantService.getAvailableTemplateVersions();
        assertEquals(1, result.size());
        assertEquals(AdminService.NEW_DESIGNER_TYPE, result.get(0).getDesignerType());
    }

    @Test
    void testGetActivityBoundTemplateVersions_PassesThroughNewDesignerType() {
        template.setDesignerType(AdminService.NEW_DESIGNER_TYPE);
        doNothing().when(merchantApiAuthorizationHelper).assertAdminOrOwnsActivity(activity.getId());
        when(activityRepository.findById(activity.getId())).thenReturn(Optional.of(activity));

        ActivityTemplate at = new ActivityTemplate();
        at.setActivity(activity);
        at.setTemplate(template);
        at.setTemplateVersion(templateVersion);
        at.setSortOrder(0);
        at.setIsEnabled(true);
        when(activityTemplateRepository.findByActivityIdAndIsEnabledTrueWithDetails(activity.getId()))
                .thenReturn(List.of(at));

        List<MerchantService.ActivityBoundTemplateVersionDto> result =
                merchantService.getActivityBoundTemplateVersions(activity.getId());

        assertEquals(1, result.size());
        assertEquals(AdminService.NEW_DESIGNER_TYPE, result.get(0).getDesignerType());
    }
}

