package com.mg.platform.service;

import com.mg.platform.domain.Device;
import com.mg.platform.domain.DeviceActivityAssignment;
import com.mg.platform.domain.Merchant;
import com.mg.platform.repo.DeviceActivityAssignmentRepository;
import com.mg.platform.repo.DeviceRepository;
import com.mg.platform.repo.MerchantRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AdminDeviceService {

    private final DeviceRepository deviceRepository;
    private final MerchantRepository merchantRepository;
    private final DeviceActivityAssignmentRepository assignmentRepository;

    public record PagedDevices(List<Device> records, long total) {}

    @Transactional(readOnly = true)
    public PagedDevices listDevices(
            Integer pageNum,
            Integer pageSize,
            Long merchantId,
            String status,
            String deviceCode,
            Boolean merchantUnassigned
    ) {
        int pn = (pageNum == null || pageNum < 1) ? 1 : pageNum;
        int ps = (pageSize == null || pageSize < 1) ? 10 : pageSize;

        String normalizedStatus = normalizeStatusOrNull(status);
        String normalizedCode = StringUtils.hasText(deviceCode) ? deviceCode.trim() : null;

        List<Device> filtered = deviceRepository.findAllWithMerchant().stream()
                .filter(d -> merchantId == null || (d.getMerchant() != null && merchantId.equals(d.getMerchant().getId())))
                .filter(d -> !Boolean.TRUE.equals(merchantUnassigned) || d.getMerchant() == null)
                .filter(d -> normalizedStatus == null || normalizedStatus.equals(d.getStatus()))
                .filter(d -> normalizedCode == null || (d.getDeviceCode() != null && d.getDeviceCode().contains(normalizedCode)))
                .sorted(Comparator.comparing(Device::getId).reversed())
                .collect(Collectors.toList());

        long total = filtered.size();
        int from = Math.min((pn - 1) * ps, filtered.size());
        int to = Math.min(from + ps, filtered.size());
        return new PagedDevices(filtered.subList(from, to), total);
    }

    @Transactional
    public Device bindMerchant(Long deviceId, Long merchantId) {
        if (deviceId == null) {
            throw new RuntimeException("deviceId is required");
        }
        if (merchantId == null) {
            throw new RuntimeException("merchantId is required");
        }
        Device device = deviceRepository.findByIdWithMerchant(deviceId)
                .orElseThrow(() -> new RuntimeException("Device not found"));
        Merchant merchant = merchantRepository.findById(merchantId)
                .orElseThrow(() -> new RuntimeException("Merchant not found"));

        Long currentMerchantId = device.getMerchant() != null ? device.getMerchant().getId() : null;
        if (currentMerchantId != null && !currentMerchantId.equals(merchantId)) {
            deactivateActiveAssignments(deviceId);
        }
        device.setMerchant(merchant);
        // When binding back to a merchant, consider it operational again.
        device.setStatus("ACTIVE");
        return deviceRepository.save(device);
    }

    @Transactional
    public Device unbindMerchant(Long deviceId) {
        if (deviceId == null) {
            throw new RuntimeException("deviceId is required");
        }
        Device device = deviceRepository.findByIdWithMerchant(deviceId)
                .orElseThrow(() -> new RuntimeException("Device not found"));
        deactivateActiveAssignments(deviceId);
        device.setMerchant(null);
        device.setStatus("INACTIVE");
        return deviceRepository.save(device);
    }

    private void deactivateActiveAssignments(Long deviceId) {
        List<DeviceActivityAssignment> assignments = assignmentRepository.findByDeviceIdAndStatus(deviceId, "ACTIVE");
        LocalDateTime now = LocalDateTime.now();
        for (DeviceActivityAssignment assignment : assignments) {
            assignment.setStatus("INACTIVE");
            assignment.setDeactivatedAt(now);
            assignmentRepository.save(assignment);
        }
    }

    private String normalizeStatusOrNull(String status) {
        if (!StringUtils.hasText(status)) {
            return null;
        }
        String normalized = status.trim().toUpperCase();
        if (!"ACTIVE".equals(normalized) && !"INACTIVE".equals(normalized)) {
            throw new RuntimeException("status must be ACTIVE or INACTIVE");
        }
        return normalized;
    }
}
