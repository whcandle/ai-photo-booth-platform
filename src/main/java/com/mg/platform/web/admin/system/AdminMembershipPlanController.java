package com.mg.platform.web.admin.system;

import com.mg.platform.common.dto.ApiResponse;
import com.mg.platform.domain.MembershipPlan;
import com.mg.platform.service.system.AdminMembershipPlanService;
import com.mg.platform.web.admin.system.dto.ChangeMembershipPlanStatusRequest;
import com.mg.platform.web.admin.system.dto.MembershipPlanCreateRequest;
import com.mg.platform.web.admin.system.dto.MembershipPlanUpdateRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin/system/membership-plans")
@RequiredArgsConstructor
public class AdminMembershipPlanController {
    private final AdminMembershipPlanService membershipPlanService;

    @GetMapping
    public ApiResponse<AdminMembershipPlanService.PagedMembershipPlans> list(
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Integer durationMonths
    ) {
        try {
            return ApiResponse.success(membershipPlanService.listPlans(pageNum, pageSize, name, status, durationMonths));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PostMapping
    public ApiResponse<MembershipPlan> create(@RequestBody MembershipPlanCreateRequest request) {
        try {
            return ApiResponse.success(membershipPlanService.createPlan(request));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping("/{planId}")
    public ApiResponse<MembershipPlan> update(
            @PathVariable Long planId,
            @RequestBody MembershipPlanUpdateRequest request
    ) {
        try {
            return ApiResponse.success(membershipPlanService.updatePlan(planId, request));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping("/{planId}/changeStatus")
    public ApiResponse<Boolean> changeStatus(
            @PathVariable Long planId,
            @RequestBody ChangeMembershipPlanStatusRequest request
    ) {
        try {
            return ApiResponse.success(membershipPlanService.changeStatus(planId, request));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }
}

