package com.mg.platform.web.admin.system;

import com.mg.platform.common.dto.ApiResponse;
import com.mg.platform.domain.PricingRule;
import com.mg.platform.service.system.AdminPricingRuleService;
import com.mg.platform.web.admin.system.dto.PricingRuleCreateRequest;
import com.mg.platform.web.admin.system.dto.PricingRuleUpdateRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin/system/pricing-rules")
@RequiredArgsConstructor
public class AdminPricingRuleController {
    private final AdminPricingRuleService pricingRuleService;

    @GetMapping
    public ApiResponse<AdminPricingRuleService.PagedPricingRules> list(
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(required = false) Long templateId
    ) {
        try {
            return ApiResponse.success(pricingRuleService.listRules(pageNum, pageSize, templateId));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PostMapping
    public ApiResponse<PricingRule> create(@RequestBody PricingRuleCreateRequest request) {
        try {
            return ApiResponse.success(pricingRuleService.createRule(request));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping("/{ruleId}")
    public ApiResponse<PricingRule> update(@PathVariable Long ruleId, @RequestBody PricingRuleUpdateRequest request) {
        try {
            return ApiResponse.success(pricingRuleService.updateRule(ruleId, request));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping("/{ruleId}/deactivate")
    public ApiResponse<Boolean> deactivate(@PathVariable Long ruleId) {
        try {
            return ApiResponse.success(pricingRuleService.deactivateRule(ruleId));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }
}

