package com.mg.platform.service;

import com.mg.platform.domain.TemplateType;
import com.mg.platform.repo.TemplateTypeRepository;
import com.mg.platform.service.designer.type.TemplateTypeRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TemplateTypeAdminServiceTest {

    @Mock
    private TemplateTypeRepository templateTypeRepository;

    @Mock
    private TemplateTypeRegistry templateTypeRegistry;

    @InjectMocks
    private TemplateTypeAdminService adminService;

    private TemplateType existing;

    @BeforeEach
    void setUp() {
        lenient().when(templateTypeRegistry.registeredKeys())
                .thenReturn(Set.of("STYLE_PORTRAIT_V1", "ID_PHOTO_V1"));

        existing = new TemplateType();
        existing.setId(10L);
        existing.setCode("EXISTING");
        existing.setName("Old");
        existing.setDescription("d0");
        existing.setStrategyKey("ID_PHOTO_V1");
        existing.setEnabled(true);
        existing.setSortOrder(5);
    }

    @Test
    void create_success() {
        when(templateTypeRepository.existsByCodeAndDeletedAtIsNull("NEW_CODE")).thenReturn(false);
        when(templateTypeRepository.save(any(TemplateType.class))).thenAnswer(inv -> {
            TemplateType t = inv.getArgument(0);
            t.setId(99L);
            return t;
        });

        TemplateTypeAdminService.CreateTemplateTypeRequest req = new TemplateTypeAdminService.CreateTemplateTypeRequest();
        req.setCode("  NEW_CODE  ");
        req.setName("Label");
        req.setDescription("desc");
        req.setStrategyKey("STYLE_PORTRAIT_V1");
        req.setEnabled(true);
        req.setSortOrder(20);

        TemplateType saved = adminService.create(req);
        assertEquals("NEW_CODE", saved.getCode());
        assertEquals("Label", saved.getName());

        ArgumentCaptor<TemplateType> cap = ArgumentCaptor.forClass(TemplateType.class);
        verify(templateTypeRepository).save(cap.capture());
        assertEquals("NEW_CODE", cap.getValue().getCode());
    }

    @Test
    void create_duplicateCode_throws() {
        when(templateTypeRepository.existsByCodeAndDeletedAtIsNull("DUP")).thenReturn(true);

        TemplateTypeAdminService.CreateTemplateTypeRequest req = new TemplateTypeAdminService.CreateTemplateTypeRequest();
        req.setCode("DUP");
        req.setName("x");

        assertThrows(RuntimeException.class, () -> adminService.create(req));
        verify(templateTypeRepository, never()).save(any());
    }

    @Test
    void create_blankCode_throws() {
        TemplateTypeAdminService.CreateTemplateTypeRequest req = new TemplateTypeAdminService.CreateTemplateTypeRequest();
        req.setCode("  ");
        req.setName("x");

        assertThrows(RuntimeException.class, () -> adminService.create(req));
    }

    @Test
    void update_changesName_preservesCode() {
        when(templateTypeRepository.findById(10L)).thenReturn(Optional.of(existing));
        when(templateTypeRepository.save(any(TemplateType.class))).thenAnswer(inv -> inv.getArgument(0));

        TemplateTypeAdminService.UpdateTemplateTypeRequest req = new TemplateTypeAdminService.UpdateTemplateTypeRequest();
        req.setName("New Name");
        req.setDescription("new desc");
        req.setSortOrder(7);

        TemplateType out = adminService.update(10L, req);
        assertEquals("EXISTING", out.getCode());
        assertEquals("New Name", out.getName());
        assertEquals("new desc", out.getDescription());
        assertEquals(7, out.getSortOrder());
    }

    @Test
    void update_notFound_throws() {
        when(templateTypeRepository.findById(404L)).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class,
                () -> adminService.update(404L, new TemplateTypeAdminService.UpdateTemplateTypeRequest()));
    }

    @Test
    void update_skipsDeleted() {
        existing.setDeletedAt(java.time.LocalDateTime.now());
        when(templateTypeRepository.findById(10L)).thenReturn(Optional.of(existing));

        assertThrows(RuntimeException.class,
                () -> adminService.update(10L, new TemplateTypeAdminService.UpdateTemplateTypeRequest()));
    }

    @Test
    void setEnabled_toggle() {
        when(templateTypeRepository.findById(10L)).thenReturn(Optional.of(existing));
        when(templateTypeRepository.save(any(TemplateType.class))).thenAnswer(inv -> inv.getArgument(0));

        TemplateType off = adminService.setEnabled(10L, false);
        assertFalse(off.isEnabled());

        TemplateType on = adminService.setEnabled(10L, true);
        assertTrue(on.isEnabled());
    }

    @Test
    void softDelete_setsDeletedAt() {
        when(templateTypeRepository.findById(10L)).thenReturn(Optional.of(existing));
        when(templateTypeRepository.save(any(TemplateType.class))).thenAnswer(inv -> inv.getArgument(0));

        assertNull(existing.getDeletedAt());
        adminService.softDelete(10L);
        assertNotNull(existing.getDeletedAt());
    }

    @Test
    void listNotDeleted_delegatesToRepository() {
        when(templateTypeRepository.findAllByDeletedAtIsNullOrderBySortOrderAscCodeAsc()).thenReturn(List.of(existing));

        List<TemplateType> list = adminService.listNotDeleted();
        assertEquals(1, list.size());
        assertEquals("EXISTING", list.get(0).getCode());
    }

    @Test
    void getById_returnsWhenNotDeleted() {
        when(templateTypeRepository.findById(10L)).thenReturn(Optional.of(existing));

        assertEquals("EXISTING", adminService.getById(10L).getCode());
    }
}
