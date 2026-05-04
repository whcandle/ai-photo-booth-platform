package com.mg.platform.service;

import com.mg.platform.domain.Merchant;
import com.mg.platform.domain.SysCustomRequirement;
import com.mg.platform.repo.MerchantRepository;
import com.mg.platform.repo.SysCustomRequirementRepository;
import com.mg.platform.web.admin.dto.CustomRequirementRequest;
import com.mg.platform.web.admin.dto.CustomRequirementView;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AdminCustomRequirementService {
    private static final Set<String> SUPPORTED_STATUS = Set.of("pending", "processing", "completed", "rejected");

    private final SysCustomRequirementRepository requirementRepository;
    private final MerchantRepository merchantRepository;

    public record PagedCustomRequirementsView(List<CustomRequirementView> records, long total) {}

    @Transactional(readOnly = true)
    public PagedCustomRequirementsView list(Long merchantId, String reqType, String status, Integer pageNum, Integer pageSize) {
        int pn = (pageNum == null || pageNum < 1) ? 1 : pageNum;
        int ps = (pageSize == null || pageSize < 1) ? 10 : pageSize;
        String reqTypeFilter = trimToNull(reqType);
        String statusFilter = normalizeStatus(status, false);

        Specification<SysCustomRequirement> spec = (root, query, cb) -> cb.equal(root.get("delFlag"), "0");
        if (merchantId != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("merchantId"), merchantId));
        }
        if (reqTypeFilter != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("reqType"), reqTypeFilter));
        }
        if (statusFilter != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), statusFilter));
        }

        PageRequest pageable = PageRequest.of(pn - 1, ps, Sort.by(Sort.Direction.DESC, "createTime"));
        Page<SysCustomRequirement> page = requirementRepository.findAll(spec, pageable);
        Map<Long, String> merchantNameMap = loadMerchantNames(page.getContent());
        List<CustomRequirementView> records = page.getContent().stream()
                .map(record -> CustomRequirementView.fromEntity(record, merchantNameMap.get(record.getMerchantId())))
                .toList();
        return new PagedCustomRequirementsView(records, page.getTotalElements());
    }

    @Transactional
    public boolean add(CustomRequirementRequest request) {
        if (request == null || request.getMerchantId() == null) {
            throw new RuntimeException("merchantId is required");
        }
        String reqType = trimToNull(request.getReqType());
        String reqDesc = trimToNull(request.getReqDesc());
        if (reqType == null || reqDesc == null) {
            throw new RuntimeException("reqType and reqDesc are required");
        }
        String status = normalizeStatus(request.getStatus(), true);
        SysCustomRequirement entity = new SysCustomRequirement();
        entity.setMerchantId(request.getMerchantId());
        entity.setReqType(reqType);
        entity.setReqDesc(reqDesc);
        entity.setStatus(status);
        entity.setDelFlag("0");
        entity.setCreateTime(LocalDateTime.now());
        entity.setUpdateTime(LocalDateTime.now());
        requirementRepository.save(entity);
        return true;
    }

    @Transactional
    public boolean edit(CustomRequirementRequest request) {
        if (request == null || request.getReqId() == null) {
            throw new RuntimeException("reqId is required");
        }
        SysCustomRequirement entity = requirementRepository.findById(request.getReqId())
                .orElseThrow(() -> new RuntimeException("Requirement not found"));
        if (!"0".equals(entity.getDelFlag())) {
            throw new RuntimeException("Requirement already deleted");
        }
        if (request.getMerchantId() != null) {
            entity.setMerchantId(request.getMerchantId());
        }
        String reqType = trimToNull(request.getReqType());
        if (reqType != null) {
            entity.setReqType(reqType);
        }
        String reqDesc = trimToNull(request.getReqDesc());
        if (reqDesc != null) {
            entity.setReqDesc(reqDesc);
        }
        if (request.getStatus() != null) {
            entity.setStatus(normalizeStatus(request.getStatus(), false));
        }
        entity.setUpdateTime(LocalDateTime.now());
        requirementRepository.save(entity);
        return true;
    }

    @Transactional
    public boolean remove(Long reqId) {
        if (reqId == null) {
            throw new RuntimeException("reqId is required");
        }
        SysCustomRequirement entity = requirementRepository.findById(reqId)
                .orElseThrow(() -> new RuntimeException("Requirement not found"));
        entity.setDelFlag("2");
        entity.setUpdateTime(LocalDateTime.now());
        requirementRepository.save(entity);
        return true;
    }

    @Transactional
    public boolean changeStatus(Long reqId, String status) {
        if (reqId == null) {
            throw new RuntimeException("reqId is required");
        }
        SysCustomRequirement entity = requirementRepository.findById(reqId)
                .orElseThrow(() -> new RuntimeException("Requirement not found"));
        if (!"0".equals(entity.getDelFlag())) {
            throw new RuntimeException("Requirement already deleted");
        }
        entity.setStatus(normalizeStatus(status, false));
        entity.setUpdateTime(LocalDateTime.now());
        requirementRepository.save(entity);
        return true;
    }

    private Map<Long, String> loadMerchantNames(List<SysCustomRequirement> records) {
        Set<Long> merchantIds = records.stream()
                .map(SysCustomRequirement::getMerchantId)
                .filter(java.util.Objects::nonNull)
                .collect(Collectors.toSet());
        return merchantRepository.findAllById(merchantIds).stream()
                .collect(Collectors.toMap(Merchant::getId, Merchant::getName, (a, b) -> a));
    }

    private String normalizeStatus(String raw, boolean fallbackToPending) {
        String status = trimToNull(raw);
        if (status == null) {
            if (fallbackToPending) {
                return "pending";
            }
            return null;
        }
        String normalized = status.toLowerCase();
        if (!SUPPORTED_STATUS.contains(normalized)) {
            throw new RuntimeException("Unsupported status: " + raw);
        }
        return normalized;
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
