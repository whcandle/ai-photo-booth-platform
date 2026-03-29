package com.mg.platform.service;

import com.mg.platform.domain.TemplateType;
import com.mg.platform.repo.TemplateTypeRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TemplateTypeRoutingServiceTest {

    @Mock
    private TemplateTypeRepository templateTypeRepository;

    @InjectMocks
    private TemplateTypeRoutingService routingService;

    @Test
    void assertEnabledCodeForCreate_knownEnabled_ok() {
        TemplateType row = row("ID_PHOTO_V1", true, "ID_PHOTO_V1");
        when(templateTypeRepository.findByCodeAndNotDeleted("ID_PHOTO_V1")).thenReturn(Optional.of(row));
        when(templateTypeRepository.findEnabledCodesOrdered()).thenReturn(List.of("ID_PHOTO_V1"));

        assertDoesNotThrow(() -> routingService.assertEnabledCodeForCreate("ID_PHOTO_V1"));
    }

    @Test
    void assertEnabledCodeForCreate_missingRow_throwsRuntime() {
        when(templateTypeRepository.findByCodeAndNotDeleted("UNKNOWN")).thenReturn(Optional.empty());
        when(templateTypeRepository.findEnabledCodesOrdered()).thenReturn(List.of("GENERIC_V1"));

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> routingService.assertEnabledCodeForCreate("UNKNOWN"));
        assertTrue(ex.getMessage().contains("Invalid designerType"));
        assertTrue(ex.getMessage().contains("UNKNOWN"));
    }

    @Test
    void assertEnabledCodeForCreate_disabled_throwsRuntime() {
        TemplateType row = row("ID_PHOTO_V1", false, "STYLE_PORTRAIT_V1");
        when(templateTypeRepository.findByCodeAndNotDeleted("ID_PHOTO_V1")).thenReturn(Optional.of(row));
        when(templateTypeRepository.findEnabledCodesOrdered()).thenReturn(List.of("GENERIC_V1"));

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> routingService.assertEnabledCodeForCreate("ID_PHOTO_V1"));
        assertTrue(ex.getMessage().contains("Invalid designerType"));
    }

    @Test
    void resolveRegistryKey_newDesignerType_mapsToStylePortraitStrategyKey() {
        TemplateType row = row(AdminService.NEW_DESIGNER_TYPE, true, "STYLE_PORTRAIT_V1");
        when(templateTypeRepository.findByCodeAndNotDeleted(AdminService.NEW_DESIGNER_TYPE))
                .thenReturn(Optional.of(row));

        assertEquals("STYLE_PORTRAIT_V1", routingService.resolveRegistryKey(AdminService.NEW_DESIGNER_TYPE));
    }

    @Test
    void resolveRegistryKey_genericV1_noStrategyKey_throws() {
        TemplateType row = row("GENERIC_V1", true, null);
        when(templateTypeRepository.findByCodeAndNotDeleted("GENERIC_V1")).thenReturn(Optional.of(row));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> routingService.resolveRegistryKey("GENERIC_V1"));
        assertTrue(ex.getMessage().contains("Unsupported designerType"));
    }

    @Test
    void resolveRegistryKey_unknownCode_throws() {
        when(templateTypeRepository.findByCodeAndNotDeleted("NOPE")).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class, () -> routingService.resolveRegistryKey("NOPE"));
    }

    private static TemplateType row(String code, boolean enabled, String strategyKey) {
        TemplateType t = new TemplateType();
        t.setId(1L);
        t.setCode(code);
        t.setName("x");
        t.setEnabled(enabled);
        t.setSortOrder(1);
        t.setStrategyKey(strategyKey);
        return t;
    }
}
