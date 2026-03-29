package com.mg.platform.service.system;

import com.mg.platform.domain.User;
import com.mg.platform.domain.Merchant;
import com.mg.platform.repo.UserRepository;
import com.mg.platform.repo.MerchantRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AdminSystemUserService {
    private static final Set<String> ALLOWED_ROLES = Set.of("ADMIN", "MERCHANT_OWNER", "MERCHANT_STAFF");
    private static final Set<String> ALLOWED_STATUSES = Set.of("ACTIVE", "INACTIVE");

    private final UserRepository userRepository;
    private final MerchantRepository merchantRepository;
    private final PasswordEncoder passwordEncoder;

    public record PagedUsers(List<User> records, long total) {}

    public PagedUsers listUsers(
            Integer pageNum,
            Integer pageSize,
            String email,
            String phone,
            String displayName,
            String status,
            String role,
            Long merchantId,
            Boolean merchantUnassigned
    ) {
        int pn = (pageNum == null || pageNum < 1) ? 1 : pageNum;
        int ps = (pageSize == null || pageSize < 1) ? 10 : pageSize;
        if (merchantId != null && Boolean.TRUE.equals(merchantUnassigned)) {
            throw new RuntimeException("merchantId and merchantUnassigned=true cannot be used together");
        }

        String normalizedStatus = (status == null || status.isBlank()) ? null : normalizeStatus(status, false);
        String normalizedRole = (role == null || role.isBlank()) ? null : normalizeRole(role, true);
        String normalizedEmail = (email == null || email.isBlank()) ? null : email.trim();
        String normalizedPhone = (phone == null || phone.isBlank()) ? null : phone.trim();
        String normalizedDisplayName = (displayName == null || displayName.isBlank()) ? null : displayName.trim();

        List<User> all = userRepository.findAll();
        List<User> filtered = all.stream()
                .filter(u -> normalizedEmail == null || (u.getEmail() != null && u.getEmail().contains(normalizedEmail)))
                .filter(u -> normalizedPhone == null || (u.getPhone() != null && u.getPhone().contains(normalizedPhone)))
                .filter(u -> normalizedDisplayName == null
                        || (u.getDisplayName() != null && u.getDisplayName().contains(normalizedDisplayName)))
                .filter(u -> normalizedStatus == null || normalizedStatus.equals(u.getStatus()))
                .filter(u -> normalizedRole == null || normalizedRole.equals(u.getRole()))
                .filter(u -> filterByMerchant(u, merchantId, merchantUnassigned))
                .sorted(Comparator.comparing(User::getId).reversed())
                .collect(Collectors.toList());

        long total = filtered.size();
        int from = Math.min((pn - 1) * ps, filtered.size());
        int to = Math.min(from + ps, filtered.size());
        return new PagedUsers(filtered.subList(from, to), total);
    }

    public Optional<User> getUser(Long userId) {
        if (userId == null) return Optional.empty();
        return userRepository.findById(userId);
    }

    public User createUser(String email, String password, String displayName, String phone, String role, String status, Long merchantId) {
        userRepository.findByEmail(email).ifPresent(u -> {
            throw new RuntimeException("Email already exists");
        });

        String normalizedRole = normalizeRole(role, true);
        String normalizedStatus = normalizeStatus(status, true);
        validateRoleMerchantBinding(normalizedRole, merchantId, true);

        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setDisplayName(displayName);
        user.setPhone(phone);
        user.setRole(normalizedRole);
        user.setStatus(normalizedStatus);
        if (merchantId != null) {
            Merchant merchant = merchantRepository.findById(merchantId).orElseThrow(() -> new RuntimeException("Merchant not found"));
            user.setMerchant(merchant);
        } else {
            user.setMerchant(null);
        }
        user.setLastLoginAt(null);
        // createdAt/updatedAt managed by JPA auditing
        return userRepository.save(user);
    }

    public User updateUser(Long userId, String displayName, String phone, String role, String status, Long merchantId) {
        User user = userRepository.findById(userId).orElseThrow(() -> new RuntimeException("User not found"));
        user.setDisplayName(displayName);
        user.setPhone(phone);

        String normalizedRole = null;
        if (role != null && !role.isBlank()) {
            normalizedRole = normalizeRole(role, true);
            user.setRole(normalizedRole);
        }
        if (status != null && !status.isBlank()) {
            user.setStatus(normalizeStatus(status, false));
        }

        String effectiveRole = normalizedRole != null ? normalizedRole : normalizeRole(user.getRole(), true);
        Long merchantIdForValidate = merchantId;
        if (merchantIdForValidate == null && user.getMerchant() != null && isMerchantRole(effectiveRole)) {
            merchantIdForValidate = user.getMerchant().getId();
        }
        validateRoleMerchantBinding(effectiveRole, merchantIdForValidate, false);

        if (merchantId != null) {
            Merchant merchant = merchantRepository.findById(merchantId).orElseThrow(() -> new RuntimeException("Merchant not found"));
            user.setMerchant(merchant);
        } else if ("ADMIN".equals(effectiveRole)) {
            user.setMerchant(null);
        }
        return userRepository.save(user);
    }

    public void deleteUser(Long userId) {
        User user = userRepository.findById(userId).orElseThrow(() -> new RuntimeException("User not found"));
        user.setStatus("INACTIVE");
        userRepository.save(user);
    }

    public void resetPassword(Long userId, String newPassword) {
        User user = userRepository.findById(userId).orElseThrow(() -> new RuntimeException("User not found"));
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        userRepository.save(user);
    }

    public void changeStatus(Long userId, String status) {
        User user = userRepository.findById(userId).orElseThrow(() -> new RuntimeException("User not found"));
        user.setStatus(normalizeStatus(status, false));
        userRepository.save(user);
    }

    private static boolean filterByMerchant(User u, Long merchantId, Boolean merchantUnassigned) {
        if (Boolean.TRUE.equals(merchantUnassigned)) {
            return u.getMerchant() == null;
        }
        if (merchantId == null) {
            return true;
        }
        return u.getMerchant() != null && merchantId.equals(u.getMerchant().getId());
    }

    /**
     * 商户侧角色必须绑定 merchantId；ADMIN 不得绑定商户。
     */
    private static boolean isMerchantRole(String role) {
        return "MERCHANT_OWNER".equals(role) || "MERCHANT_STAFF".equals(role);
    }

    private static String normalizeRole(String role, boolean required) {
        if (role == null || role.isBlank()) {
            if (required) {
                throw new RuntimeException("role is required");
            }
            return null;
        }
        String normalized = role.trim().toUpperCase();
        if (!ALLOWED_ROLES.contains(normalized)) {
            throw new RuntimeException("role must be one of ADMIN / MERCHANT_OWNER / MERCHANT_STAFF");
        }
        return normalized;
    }

    private static String normalizeStatus(String status, boolean allowDefault) {
        if (status == null || status.isBlank()) {
            if (allowDefault) {
                return "ACTIVE";
            }
            throw new RuntimeException("status is required");
        }
        String normalized = status.trim().toUpperCase();
        if (!ALLOWED_STATUSES.contains(normalized)) {
            throw new RuntimeException("status must be ACTIVE or INACTIVE");
        }
        return normalized;
    }

    private void validateRoleMerchantBinding(String role, Long merchantId, boolean isCreate) {
        if (role == null || role.isBlank()) {
            if (isCreate) {
                throw new RuntimeException("role is required");
            }
            return;
        }
        if ("ADMIN".equals(role)) {
            if (merchantId != null) {
                throw new RuntimeException("ADMIN user must not be assigned to a merchant");
            }
            return;
        }
        if (isMerchantRole(role)) {
            if (merchantId == null) {
                throw new RuntimeException("merchantId is required for role " + role);
            }
        }
    }
}

