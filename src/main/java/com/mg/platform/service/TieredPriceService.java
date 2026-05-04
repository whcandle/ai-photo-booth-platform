package com.mg.platform.service;

import com.mg.platform.domain.SysTieredPrice;
import com.mg.platform.repo.SysTieredPriceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class TieredPriceService {
    private static final String STATUS_ACTIVE = "active";
    private static final String STATUS_DISABLED = "disabled";

    private final SysTieredPriceRepository tieredPriceRepository;

    @Transactional(readOnly = true)
    public List<SysTieredPrice> list() {
        return tieredPriceRepository.findAllByOrderByMinPointsAscPriceIdAsc();
    }

    @Transactional
    public boolean add(SysTieredPrice request) {
        validateForWrite(request, false);
        if (request.getStatus() == null || request.getStatus().isBlank()) {
            request.setStatus(STATUS_ACTIVE);
        } else {
            request.setStatus(normalizeStatus(request.getStatus()));
        }
        request.setCreateTime(LocalDateTime.now());
        request.setUpdateTime(LocalDateTime.now());
        tieredPriceRepository.save(request);
        return true;
    }

    @Transactional
    public boolean update(SysTieredPrice request) {
        validateForWrite(request, true);
        SysTieredPrice existing = tieredPriceRepository.findById(request.getPriceId())
                .orElseThrow(() -> new RuntimeException("Tiered price not found"));
        existing.setName(trimmed(request.getName()));
        existing.setMinPoints(request.getMinPoints());
        existing.setMaxPoints(request.getMaxPoints());
        existing.setPricePerPoint(request.getPricePerPoint());
        existing.setStatus(normalizeStatus(request.getStatus() == null ? existing.getStatus() : request.getStatus()));
        existing.setRemark(trimmedOrNull(request.getRemark()));
        existing.setUpdateBy(trimmedOrNull(request.getUpdateBy()));
        existing.setUpdateTime(LocalDateTime.now());
        tieredPriceRepository.save(existing);
        return true;
    }

    @Transactional
    public boolean delete(Long priceId) {
        if (priceId == null) {
            throw new RuntimeException("priceId is required");
        }
        tieredPriceRepository.deleteById(priceId);
        return true;
    }

    @Transactional
    public boolean changeStatus(Long priceId, String status) {
        if (priceId == null) {
            throw new RuntimeException("priceId is required");
        }
        SysTieredPrice existing = tieredPriceRepository.findById(priceId)
                .orElseThrow(() -> new RuntimeException("Tiered price not found"));
        existing.setStatus(normalizeStatus(status));
        existing.setUpdateTime(LocalDateTime.now());
        tieredPriceRepository.save(existing);
        return true;
    }

    private void validateForWrite(SysTieredPrice request, boolean requireId) {
        if (request == null) {
            throw new RuntimeException("request is required");
        }
        if (requireId && request.getPriceId() == null) {
            throw new RuntimeException("priceId is required");
        }
        if (request.getName() == null || request.getName().isBlank()) {
            throw new RuntimeException("name is required");
        }
        if (request.getMinPoints() == null || request.getMinPoints() < 0) {
            throw new RuntimeException("minPoints must be >= 0");
        }
        if (request.getMaxPoints() == null) {
            throw new RuntimeException("maxPoints is required");
        }
        if (request.getMaxPoints() != -1 && request.getMaxPoints() < request.getMinPoints()) {
            throw new RuntimeException("maxPoints must be -1 or >= minPoints");
        }
        if (request.getPricePerPoint() == null || request.getPricePerPoint().compareTo(BigDecimal.ZERO) <= 0) {
            throw new RuntimeException("pricePerPoint must be > 0");
        }
    }

    private String normalizeStatus(String status) {
        if (status == null || status.isBlank()) {
            throw new RuntimeException("status is required");
        }
        String normalized = status.trim().toLowerCase();
        if (!STATUS_ACTIVE.equals(normalized) && !STATUS_DISABLED.equals(normalized)) {
            throw new RuntimeException("status must be active or disabled");
        }
        return normalized;
    }

    private String trimmed(String value) {
        return value == null ? null : value.trim();
    }

    private String trimmedOrNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
