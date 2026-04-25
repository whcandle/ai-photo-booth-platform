package com.mg.platform.service.system;

import com.mg.platform.domain.PricingRule;
import com.mg.platform.domain.Template;
import com.mg.platform.repo.PricingRuleRepository;
import com.mg.platform.repo.TemplateRepository;
import com.mg.platform.repo.UserRepository;
import com.mg.platform.web.admin.system.dto.PricingRuleCreateRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminPricingRuleServiceTest {

    @Mock
    private PricingRuleRepository pricingRuleRepository;

    @Mock
    private TemplateRepository templateRepository;

    @Mock
    private UserRepository userRepository;

    private AdminPricingRuleService service;

    @BeforeEach
    void setUp() {
        service = new AdminPricingRuleService(pricingRuleRepository, templateRepository, userRepository);
        SecurityContextHolder.clearContext();
    }

    @Test
    void createRule_savesTemplateBasedRule() {
        Template template = new Template();
        template.setId(101L);
        when(templateRepository.findByIdNotDeleted(101L)).thenReturn(Optional.of(template));
        when(pricingRuleRepository.save(any(PricingRule.class))).thenAnswer(invocation -> {
            PricingRule saved = invocation.getArgument(0);
            saved.setId(1L);
            return saved;
        });

        PricingRuleCreateRequest req = new PricingRuleCreateRequest();
        req.setTemplateId(101L);
        req.setCreditsPerItem(8);
        req.setEffectiveFrom(LocalDateTime.of(2026, 1, 1, 0, 0));
        req.setEffectiveTo(null);

        PricingRule result = service.createRule(req);

        assertNotNull(result);
        assertEquals(101L, result.getTemplateId());
        assertEquals(8, result.getCreditsPerItem());
        assertEquals("GLOBAL", result.getScope());

        ArgumentCaptor<PricingRule> captor = ArgumentCaptor.forClass(PricingRule.class);
        verify(pricingRuleRepository).save(captor.capture());
        assertEquals(101L, captor.getValue().getTemplateId());
        assertEquals(8, captor.getValue().getCreditsPerItem());
    }

    @Test
    void createRule_templateNotFound_throws() {
        when(templateRepository.findByIdNotDeleted(999L)).thenReturn(Optional.empty());

        PricingRuleCreateRequest req = new PricingRuleCreateRequest();
        req.setTemplateId(999L);
        req.setCreditsPerItem(2);
        req.setEffectiveFrom(LocalDateTime.of(2026, 1, 1, 0, 0));

        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.createRule(req));
        assertTrue(ex.getMessage().contains("Template not found"));
        verify(pricingRuleRepository, never()).save(any(PricingRule.class));
    }

    @Test
    void listRules_filtersGlobalAndTemplateId() {
        PricingRule globalTpl100 = new PricingRule();
        globalTpl100.setId(1L);
        globalTpl100.setScope("GLOBAL");
        globalTpl100.setTemplateId(100L);
        globalTpl100.setEffectiveFrom(LocalDateTime.of(2026, 1, 1, 0, 0));

        PricingRule globalTpl200 = new PricingRule();
        globalTpl200.setId(2L);
        globalTpl200.setScope("GLOBAL");
        globalTpl200.setTemplateId(200L);
        globalTpl200.setEffectiveFrom(LocalDateTime.of(2026, 1, 2, 0, 0));

        PricingRule merchantTpl100 = new PricingRule();
        merchantTpl100.setId(3L);
        merchantTpl100.setScope("MERCHANT");
        merchantTpl100.setTemplateId(100L);
        merchantTpl100.setEffectiveFrom(LocalDateTime.of(2026, 1, 3, 0, 0));

        when(pricingRuleRepository.findAll()).thenReturn(List.of(globalTpl100, globalTpl200, merchantTpl100));

        AdminPricingRuleService.PagedPricingRules page = service.listRules(1, 10, 100L);

        assertEquals(1, page.records().size());
        assertEquals(100L, page.records().get(0).getTemplateId());
        assertEquals("GLOBAL", page.records().get(0).getScope());
        assertEquals(1, page.total());
    }

    @Test
    void findApplicableRule_usesTemplateIdAndReturnsTopRule() {
        Template template = new Template();
        template.setId(123L);
        when(templateRepository.findByIdNotDeleted(123L)).thenReturn(Optional.of(template));

        PricingRule best = new PricingRule();
        best.setId(10L);
        best.setTemplateId(123L);
        best.setScope("GLOBAL");

        when(pricingRuleRepository.findApplicableGlobalRule(eq(123L), any(LocalDateTime.class)))
                .thenReturn(List.of(best));

        Optional<PricingRule> result = service.findApplicableRule(123L, LocalDateTime.of(2026, 2, 1, 0, 0));

        assertTrue(result.isPresent());
        assertEquals(10L, result.get().getId());
    }

    @Test
    void findApplicableRule_templateIdRequired_noFallback() {
        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.findApplicableRule(null, LocalDateTime.now()));
        assertTrue(ex.getMessage().contains("templateId is required"));
        verify(pricingRuleRepository, never()).findApplicableGlobalRule(any(Long.class), any(LocalDateTime.class));
    }

    @Test
    void findApplicableRule_returnsEmptyWhenNoRule() {
        Template template = new Template();
        template.setId(123L);
        when(templateRepository.findByIdNotDeleted(123L)).thenReturn(Optional.of(template));
        when(pricingRuleRepository.findApplicableGlobalRule(eq(123L), any(LocalDateTime.class))).thenReturn(List.of());

        Optional<PricingRule> result = service.findApplicableRule(123L, LocalDateTime.now());

        assertFalse(result.isPresent());
    }
}
