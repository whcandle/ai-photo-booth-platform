package com.mg.platform.service;

import com.mg.platform.domain.Merchant;
import com.mg.platform.repo.MerchantRepository;
import com.mg.platform.web.admin.dto.MerchantCreateRequest;
import com.mg.platform.web.admin.dto.MerchantUpdateRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AdminMerchantService {

    private static final String DEFAULT_TIMEZONE = "Asia/Shanghai";

    private final MerchantRepository merchantRepository;

    public record PagedMerchants(List<Merchant> records, long total) {}

    public PagedMerchants listMerchants(
            Integer pageNum,
            Integer pageSize,
            String name,
            String code,
            String status
    ) {
        int pn = (pageNum == null || pageNum < 1) ? 1 : pageNum;
        int ps = (pageSize == null || pageSize < 1) ? 10 : pageSize;

        List<Merchant> filtered = merchantRepository.findAll().stream()
                .filter(m -> !StringUtils.hasText(name) || (m.getName() != null && m.getName().contains(name.trim())))
                .filter(m -> !StringUtils.hasText(code) || (m.getCode() != null && m.getCode().contains(code.trim())))
                .filter(m -> !StringUtils.hasText(status) || status.equals(m.getStatus()))
                .sorted(Comparator.comparing(Merchant::getId).reversed())
                .collect(Collectors.toList());

        long total = filtered.size();
        int from = Math.min((pn - 1) * ps, filtered.size());
        int to = Math.min(from + ps, filtered.size());
        return new PagedMerchants(filtered.subList(from, to), total);
    }

    @Transactional(readOnly = true)
    public Optional<Merchant> getMerchant(Long id) {
        if (id == null) {
            return Optional.empty();
        }
        return merchantRepository.findById(id);
    }

    @Transactional
    public Merchant createMerchant(MerchantCreateRequest request) {
        if (request == null || !StringUtils.hasText(request.getName())) {
            throw new RuntimeException("name is required");
        }

        String code = resolveCodeForCreate(request.getCode());
        Merchant m = new Merchant();
        m.setCode(code);
        m.setName(request.getName().trim());
        m.setStatus(normalizeStatus(request.getStatus(), true));
        m.setContactName(trimToNull(request.getContactName()));
        m.setContactPhone(trimToNull(request.getContactPhone()));
        m.setContactEmail(trimToNull(request.getContactEmail()));
        m.setCountry(trimToNull(request.getCountry()));
        m.setTimezone(StringUtils.hasText(request.getTimezone()) ? request.getTimezone().trim() : DEFAULT_TIMEZONE);
        m.setCurrency(StringUtils.hasText(request.getCurrency()) ? request.getCurrency().trim() : "USD");
        m.setCommissionRate(request.getCommissionRate() != null ? request.getCommissionRate() : java.math.BigDecimal.ZERO);
        return merchantRepository.save(m);
    }

    @Transactional
    public Merchant updateMerchant(Long id, MerchantUpdateRequest request) {
        if (id == null) {
            throw new RuntimeException("id is required");
        }
        if (request == null) {
            throw new RuntimeException("request body is required");
        }
        Merchant m = merchantRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Merchant not found"));

        if (StringUtils.hasText(request.getName())) {
            m.setName(request.getName().trim());
        }
        if (StringUtils.hasText(request.getCode())) {
            String newCode = request.getCode().trim();
            if (merchantRepository.existsByCodeAndIdNot(newCode, id)) {
                throw new RuntimeException("code already exists: " + newCode);
            }
            m.setCode(newCode);
        }
        if (StringUtils.hasText(request.getStatus())) {
            m.setStatus(normalizeStatus(request.getStatus(), false));
        }
        if (request.getContactName() != null) {
            m.setContactName(trimToNull(request.getContactName()));
        }
        if (request.getContactPhone() != null) {
            m.setContactPhone(trimToNull(request.getContactPhone()));
        }
        if (request.getContactEmail() != null) {
            m.setContactEmail(trimToNull(request.getContactEmail()));
        }
        if (request.getCountry() != null) {
            m.setCountry(trimToNull(request.getCountry()));
        }
        if (StringUtils.hasText(request.getTimezone())) {
            m.setTimezone(request.getTimezone().trim());
        }
        if (StringUtils.hasText(request.getCurrency())) {
            m.setCurrency(request.getCurrency().trim());
        }
        if (request.getCommissionRate() != null) {
            m.setCommissionRate(request.getCommissionRate());
        }
        return merchantRepository.save(m);
    }

    @Transactional
    public Merchant enableMerchant(Long id) {
        return setStatus(id, "ACTIVE");
    }

    @Transactional
    public Merchant disableMerchant(Long id) {
        return setStatus(id, "INACTIVE");
    }

    private Merchant setStatus(Long id, String status) {
        if (id == null) {
            throw new RuntimeException("id is required");
        }
        Merchant m = merchantRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Merchant not found"));
        m.setStatus(status);
        return merchantRepository.save(m);
    }

    private String resolveCodeForCreate(String requestedCode) {
        if (StringUtils.hasText(requestedCode)) {
            String c = requestedCode.trim();
            if (c.length() > 64) {
                throw new RuntimeException("code must be at most 64 characters");
            }
            merchantRepository.findByCode(c).ifPresent(x -> {
                throw new RuntimeException("code already exists: " + c);
            });
            return c;
        }
        return generateUniqueCode();
    }

    private String generateUniqueCode() {
        for (int i = 0; i < 5; i++) {
            String code = "MER_" + System.currentTimeMillis() + "_" + (long) (Math.random() * 1_000_000);
            if (merchantRepository.findByCode(code).isEmpty()) {
                return code;
            }
        }
        throw new RuntimeException("Cannot generate unique merchant code");
    }

    private static String normalizeStatus(String status, boolean allowDefault) {
        if (!StringUtils.hasText(status)) {
            if (allowDefault) {
                return "ACTIVE";
            }
            throw new RuntimeException("status is required");
        }
        String s = status.trim().toUpperCase();
        if (!"ACTIVE".equals(s) && !"INACTIVE".equals(s)) {
            throw new RuntimeException("status must be ACTIVE or INACTIVE");
        }
        return s;
    }

    private static String trimToNull(String s) {
        if (s == null) {
            return null;
        }
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }
}
