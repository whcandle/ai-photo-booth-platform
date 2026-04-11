package com.mg.platform.service;

import com.mg.platform.domain.TemplateType;
import com.mg.platform.repo.TemplateTypeRepository;
import com.mg.platform.storage.ObjectStorageException;
import com.mg.platform.storage.ObjectStorageService;
import com.mg.platform.service.designer.type.TemplateTypeRegistry;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * 运营字典 CRUD：{@code template_types}。更新请求<strong>不允许修改</strong> {@code code}。
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TemplateTypeAdminService {

    private final TemplateTypeRepository templateTypeRepository;
    private final TemplateTypeRegistry templateTypeRegistry;
    private final ObjectStorageService objectStorageService;

    /** Default baseline package key prefix for template types. */
    @Value("${oss.template-type-default-package-key-prefix:templates/_defaults/template-types}")
    private String templateTypeDefaultPackageKeyPrefix;

    public List<TemplateType> listNotDeleted() {
        return templateTypeRepository.findAllByDeletedAtIsNullOrderBySortOrderAscCodeAsc();
    }

    /**
     * @param enabledOnly when {@code true}, only enabled and not deleted; when {@code null/false}, all not deleted
     */
    public List<TemplateType> listNotDeleted(Boolean enabledOnly) {
        List<TemplateType> all = listNotDeleted();
        if (Boolean.TRUE.equals(enabledOnly)) {
            return all.stream().filter(TemplateType::isEnabled).toList();
        }
        return all;
    }

    public TemplateType getById(Long id) {
        return templateTypeRepository.findById(id)
                .filter(t -> t.getDeletedAt() == null)
                .orElseThrow(() -> new RuntimeException("Template type not found"));
    }

    public List<StrategyOption> listStrategyOptions() {
        return templateTypeRegistry.registeredKeys().stream()
                .map(k -> new StrategyOption(k, k))
                .toList();
    }

    @Transactional
    public TemplateType create(CreateTemplateTypeRequest request) {
        String code = request.getCode() == null ? null : request.getCode().trim();
        if (code == null || code.isEmpty()) {
            throw new RuntimeException("code is required");
        }
        if (templateTypeRepository.existsByCodeAndDeletedAtIsNull(code)) {
            throw new RuntimeException("Template type code already exists: " + code);
        }
        TemplateType t = new TemplateType();
        t.setCode(code);
        t.setName(request.getName() == null ? "" : request.getName().trim());
        t.setDescription(request.getDescription());
        t.setStrategyKey(normalizeAndValidateStrategyKey(request.getStrategyKey()));
        t.setDesignerSchemaKey(request.getDesignerSchemaKey());
        t.setEnabled(request.isEnabled());
        t.setSortOrder(request.getSortOrder());
        return templateTypeRepository.save(t);
    }

    /**
     * 更新展示字段与策略元数据；{@code code} 不可通过本接口修改（请求体不含 code）。
     */
    @Transactional
    public TemplateType update(Long id, UpdateTemplateTypeRequest request) {
        TemplateType t = getById(id);
        if (request.getName() != null) {
            t.setName(request.getName().trim());
        }
        if (request.getDescription() != null) {
            t.setDescription(request.getDescription());
        }
        if (request.getStrategyKey() != null) {
            t.setStrategyKey(normalizeAndValidateStrategyKey(request.getStrategyKey()));
        }
        if (request.getDesignerSchemaKey() != null) {
            t.setDesignerSchemaKey(
                    request.getDesignerSchemaKey().isBlank() ? null : request.getDesignerSchemaKey().trim());
        }
        if (request.getSortOrder() != null) {
            t.setSortOrder(request.getSortOrder());
        }
        if (request.getEnabled() != null) {
            t.setEnabled(request.getEnabled());
        }
        return templateTypeRepository.save(t);
    }

    @Transactional
    public TemplateType setEnabled(Long id, boolean enabled) {
        TemplateType t = getById(id);
        t.setEnabled(enabled);
        return templateTypeRepository.save(t);
    }

    @Transactional
    public void softDelete(Long id) {
        TemplateType t = getById(id);
        t.setDeletedAt(LocalDateTime.now());
        templateTypeRepository.save(t);
    }

    /**
     * 管理端上传/覆盖模板类型默认基线包（MVP）：
     * - 上传 ZIP 到 OSS（固定 key：{prefix}/{templateTypeCode}/package.zip）
     * - 校验 ZIP 基本结构（不校验 templateCode/version）
     * - 回写 template_types.default_package_object_key / default_package_checksum
     */
    @Transactional
    public TemplateType uploadDefaultPackage(Long templateTypeId, MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new RuntimeException("file is required");
        }
        TemplateType t = getById(templateTypeId);
        byte[] bytes = file.getBytes();
        validateDefaultBaselineZip(bytes);
        String checksum = calculateSHA256(new ByteArrayInputStream(bytes));
        String objectKey = buildTemplateTypeDefaultPackageObjectKey(t.getCode());
        try {
            objectStorageService.putObject(objectKey, bytes, "application/zip");
        } catch (ObjectStorageException e) {
            throw new RuntimeException("failed to upload default package to object storage: " + e.getMessage(), e);
        }
        t.setDefaultPackageObjectKey(objectKey);
        t.setDefaultPackageChecksum(checksum);
        return templateTypeRepository.save(t);
    }

    private String buildTemplateTypeDefaultPackageObjectKey(String templateTypeCode) {
        String prefix =
                (templateTypeDefaultPackageKeyPrefix == null || templateTypeDefaultPackageKeyPrefix.isBlank())
                        ? "templates/_defaults/template-types"
                        : templateTypeDefaultPackageKeyPrefix.trim();
        while (prefix.startsWith("/")) {
            prefix = prefix.substring(1);
        }
        while (prefix.endsWith("/")) {
            prefix = prefix.substring(0, prefix.length() - 1);
        }
        String code = sanitizeKeySegment(templateTypeCode);
        return prefix + "/" + code + "/package.zip";
    }

    private static String sanitizeKeySegment(String raw) {
        if (!StringUtils.hasText(raw)) {
            return "unknown";
        }
        return raw.trim().replaceAll("[^a-zA-Z0-9._-]", "_");
    }

    private void validateDefaultBaselineZip(byte[] zipBytes) {
        if (zipBytes == null || zipBytes.length == 0) {
            throw new RuntimeException("package zip is empty");
        }
        Set<String> names = new HashSet<>();
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(zipBytes))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                names.add(entry.getName());
            }
        } catch (Exception e) {
            throw new RuntimeException("invalid package zip: " + e.getMessage(), e);
        }
        requireEntry(names, "manifest.json");
        requireEntry(names, "rules.json");
        requireEntry(names, "flow.json");
        requireEntry(names, "ai.json");
        boolean hasAssets = names.stream().anyMatch(n -> n.startsWith("assets/"));
        if (!hasAssets) {
            throw new RuntimeException("invalid package: assets/ directory content not found");
        }
    }

    private void requireEntry(Set<String> names, String requiredFile) {
        if (!names.contains(requiredFile)) {
            throw new RuntimeException("invalid package: missing " + requiredFile);
        }
    }

    private String calculateSHA256(InputStream inputStream) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[8192];
            int bytesRead;
            while ((bytesRead = inputStream.read(buffer)) != -1) {
                digest.update(buffer, 0, bytesRead);
            }
            byte[] hash = digest.digest();
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) {
                    hexString.append('0');
                }
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (Exception e) {
            throw new RuntimeException("failed to calculate checksum", e);
        }
    }

    private String normalizeAndValidateStrategyKey(String strategyKey) {
        if (strategyKey == null || strategyKey.isBlank()) {
            return null;
        }
        String normalized = strategyKey.trim();
        Set<String> allowed = templateTypeRegistry.registeredKeys();
        if (!allowed.contains(normalized)) {
            throw new RuntimeException(
                    "Invalid strategyKey: " + normalized + ". Allowed values: " + String.join(", ", allowed));
        }
        return normalized;
    }

    @Data
    public static class CreateTemplateTypeRequest {
        private String code;
        private String name;
        private String description;
        private String strategyKey;
        private String designerSchemaKey;
        private boolean enabled = true;
        private int sortOrder;
    }

    @Data
    public static class UpdateTemplateTypeRequest {
        private String name;
        private String description;
        private String strategyKey;
        private String designerSchemaKey;
        private Integer sortOrder;
        private Boolean enabled;
    }

    @Data
    public static class StrategyOption {
        private final String key;
        private final String label;
    }
}
