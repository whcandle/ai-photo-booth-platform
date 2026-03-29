package com.mg.platform.security;

import com.mg.platform.domain.Activity;
import com.mg.platform.repo.ActivityRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * 商户 API：非 ADMIN 时强制 JWT 中的 merchantId 与操作范围一致。
 */
@Component
@RequiredArgsConstructor
public class MerchantApiAuthorizationHelper {

    private final ActivityRepository activityRepository;

    public void assertAdminOrSameMerchant(Long merchantId) {
        if (merchantId == null) {
            throw new AccessDeniedException("merchantId is required");
        }
        PlatformUserDetails user = currentUserDetailsOrThrow();
        if (user.isAdmin()) {
            return;
        }
        if (user.getMerchantId() == null || !user.getMerchantId().equals(merchantId)) {
            throw new AccessDeniedException("Merchant scope mismatch");
        }
    }

    public void assertAdminOrOwnsActivity(Long activityId) {
        Activity activity = activityRepository.findById(activityId)
                .orElseThrow(() -> new RuntimeException("Activity not found: " + activityId));
        assertAdminOrSameMerchant(activity.getMerchant().getId());
    }

    /**
     * 商户可见的公共目录类接口：非管理员须已绑定 merchantId。
     */
    public void assertAdminOrMerchantWithAssignment() {
        PlatformUserDetails user = currentUserDetailsOrThrow();
        if (user.isAdmin()) {
            return;
        }
        if (user.getMerchantId() == null) {
            throw new AccessDeniedException("Merchant account has no merchant assignment");
        }
    }

    private static PlatformUserDetails currentUserDetailsOrThrow() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof PlatformUserDetails user)) {
            throw new AccessDeniedException("Unauthorized");
        }
        return user;
    }
}
