package com.mg.platform.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mg.platform.common.util.TemplatePackageKeyUtil;
import com.mg.platform.domain.Template;
import com.mg.platform.domain.TemplateType;
import com.mg.platform.domain.TemplateVersion;
import com.mg.platform.domain.User;
import com.mg.platform.repo.ActivityTemplateRepository;
import com.mg.platform.repo.TemplateRepository;
import com.mg.platform.repo.TemplateTypeRepository;
import com.mg.platform.repo.TemplateVersionRepository;
import com.mg.platform.web.admin.dto.AdminTemplateActiveVersionDto;
import com.mg.platform.web.admin.dto.AdminTemplateListItemDto;
import com.mg.platform.web.admin.dto.AdminTemplateListPageDto;
import com.mg.platform.storage.ObjectStorageException;
import com.mg.platform.storage.ObjectStorageService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

@Service
@RequiredArgsConstructor
@Slf4j
public class AdminService {
    // Phase 1: designerType 收口（创建入口统一校验与默认值）
    /** 新增类型占位：仅输入层合法化；Designer 生成/导出在后续 Phase 接入。 */
    public static final String NEW_DESIGNER_TYPE = "NEW_DESIGNER_TYPE";

    private static final String DEFAULT_DESIGNER_TYPE = "GENERIC_V1";

    private final TemplateRepository templateRepository;
    private final TemplateVersionRepository templateVersionRepository;
    private final ActivityTemplateRepository activityTemplateRepository;
    private final TemplateTypeRoutingService templateTypeRoutingService;
    private final TemplateTypeRepository templateTypeRepository;
    private final ObjectStorageService objectStorageService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    /** 管理端写入 template_versions.package_url 的预签名有效期（分钟），仅当创建时未传 URL、从 OSS key 拉包后自动生成。 */
    @Value("${oss.sign-expire-minutes.admin-package-url:10080}")
    private int adminPackageUrlSignExpireMinutes;

    /** 模板包在 OSS 上的 key 前缀，实际 key：{@code {prefix}/{templateCode}/{version}/package.zip}}（段内非安全字符会替换为 _} */
    @Value("${oss.template-package-key-prefix:templates}")
    private String templatePackageKeyPrefix;

    private static final Set<String> TEMPLATE_LIST_SORT_WHITELIST =
            Set.of("code", "name", "createdAt", "updatedAt", "status");

    public List<Template> getAllTemplates(boolean includeDeleted) {
        if (includeDeleted) {
            return templateRepository.findAll();
        } else {
            return templateRepository.findAllNotDeleted();
        }
    }

    /**
     * 管理端模板分页列表：轻量 DTO，含 designer 类型展示名、创建人、最新 ACTIVE 版本（version/checksum）。
     * 缩略图仅用模板 {@code coverUrl}；不返回 OSS key / package URL。
     *
     * @param page 从 0 开始
     * @param size 每页条数，建议上限由调用方控制
     * @param search Code / Name 模糊匹配（OR，忽略大小写）
     * @param type 精确匹配 {@link Template#getType()}
     * @param designerType 精确匹配 {@link Template#getDesignerType()} code
     * @param status 精确匹配 {@link Template#getStatus()}
     * @param sortBy 白名单：code, name, createdAt, updatedAt, status；非法回退 createdAt
     * @param sortDir asc / desc，默认 desc
     */
    @Transactional(readOnly = true)
    public AdminTemplateListPageDto listTemplatesPage(
            boolean includeDeleted,
            int page,
            int size,
            String search,
            String type,
            String designerType,
            String status,
            String sortBy,
            String sortDir) {
        Specification<Template> spec =
                AdminTemplateListSpecifications.forAdminList(
                        includeDeleted, search, type, designerType, status);
        Sort sort = resolveTemplateListSort(sortBy, sortDir);
        Pageable pageable = PageRequest.of(page, size, sort);
        Page<Template> pg = templateRepository.findAll(spec, pageable);
        List<Long> ids = pg.getContent().stream().map(Template::getId).toList();

        Map<Long, TemplateVersion> bestActive = new HashMap<>();
        if (!ids.isEmpty()) {
            List<TemplateVersion> actives =
                    templateVersionRepository.findByTemplate_IdInAndStatus(ids, "ACTIVE");
            for (TemplateVersion tv : actives) {
                Template tpl = tv.getTemplate();
                if (tpl == null || tpl.getId() == null) {
                    log.warn("[admin] listTemplatesPage: skip TemplateVersion id={} with missing template ref", tv.getId());
                    continue;
                }
                Long tid = tpl.getId();
                TemplateVersion prev = bestActive.get(tid);
                if (prev == null || versionIsNewerThan(tv, prev)) {
                    bestActive.put(tid, tv);
                }
            }
        }

        Map<String, String> designerNames = new HashMap<>();
        for (TemplateType tt : templateTypeRepository.findAllByDeletedAtIsNullOrderBySortOrderAscCodeAsc()) {
            designerNames.put(tt.getCode(), tt.getName());
        }

        List<AdminTemplateListItemDto> rows = new ArrayList<>();
        for (Template t : pg.getContent()) {
            TemplateVersion av = bestActive.get(t.getId());
            AdminTemplateActiveVersionDto avDto = toActiveVersionSummary(av);
            String dtName = designerNames.getOrDefault(t.getDesignerType(), t.getDesignerType());
            rows.add(
                    AdminTemplateListItemDto.builder()
                            .id(t.getId())
                            .code(t.getCode())
                            .name(t.getName())
                            .type(t.getType())
                            .designerTypeName(dtName)
                            .status(t.getStatus())
                            .coverUrl(blankToNull(t.getCoverUrl()))
                            .createdByName(resolveCreatedByDisplayName(t.getCreatedBy()))
                            .createdAt(t.getCreatedAt())
                            .updatedAt(t.getUpdatedAt())
                            .activeVersion(avDto)
                            .deletedAt(t.getDeletedAt())
                            .build());
        }
        return new AdminTemplateListPageDto(
                rows, pg.getTotalElements(), pg.getTotalPages(), pg.getSize(), pg.getNumber());
    }

    private static Sort resolveTemplateListSort(String sortBy, String sortDir) {
        String prop = "createdAt";
        if (StringUtils.hasText(sortBy)) {
            String t = sortBy.trim();
            if (TEMPLATE_LIST_SORT_WHITELIST.contains(t)) {
                prop = t;
            }
        }
        boolean asc = StringUtils.hasText(sortDir) && "asc".equalsIgnoreCase(sortDir.trim());
        return Sort.by(asc ? Sort.Direction.ASC : Sort.Direction.DESC, prop);
    }

    private static String resolveCreatedByDisplayName(User user) {
        if (user == null) {
            return null;
        }
        if (StringUtils.hasText(user.getDisplayName())) {
            return user.getDisplayName().trim();
        }
        return user.getEmail();
    }

    /**
     * 老数据可能 checksum 为空、仅有 package_url；仍返回 version 供列表/摘要展示，checksum 可 null。
     */
    private static AdminTemplateActiveVersionDto toActiveVersionSummary(TemplateVersion av) {
        if (av == null) {
            return null;
        }
        String ver = av.getVersion();
        if (!StringUtils.hasText(ver)) {
            return null;
        }
        String cs = av.getChecksum();
        return new AdminTemplateActiveVersionDto(
                ver.trim(), StringUtils.hasText(cs) ? cs.trim() : null);
    }

    private static boolean versionIsNewerThan(TemplateVersion a, TemplateVersion b) {
        LocalDateTime ta = a.getUpdatedAt() != null ? a.getUpdatedAt() : a.getCreatedAt();
        LocalDateTime tb = b.getUpdatedAt() != null ? b.getUpdatedAt() : b.getCreatedAt();
        if (ta != null && tb != null) {
            int c = ta.compareTo(tb);
            if (c != 0) {
                return c > 0;
            }
        } else if (ta != null) {
            return true;
        } else if (tb != null) {
            return false;
        }
        Long ida = a.getId();
        Long idb = b.getId();
        if (ida != null && idb != null) {
            return ida > idb;
        }
        return false;
    }

    /**
     * 管理端单条模板；附带 {@link Template#setDesignerStrategyKey}（由 {@link TemplateTypeRoutingService#resolveRegistryKey}
     * 解析，与导出/Publish 同源）。解析失败时字段为 null，前端可隐藏设计器专用面板。
     */
    @Transactional(readOnly = true)
    public Template getTemplateById(Long id) {
        Template template = templateRepository.findByIdNotDeleted(id)
                .orElseThrow(() -> new RuntimeException("Template not found"));
        try {
            String key = templateTypeRoutingService.resolveRegistryKey(template.getDesignerType());
            template.setDesignerStrategyKey(key);
        } catch (IllegalArgumentException ex) {
            log.warn(
                    "[admin] getTemplate id={} designerType={}: no designerStrategyKey ({})",
                    id,
                    template.getDesignerType(),
                    ex.getMessage());
        }
        return template;
    }

    public Template createTemplate(CreateTemplateRequest request) {
        Template template = new Template();
        template.setCode(request.getCode());
        template.setName(request.getName());
        template.setDescription(request.getDescription());
        template.setType(request.getType());
        template.setDesignerType(resolveAndValidateDesignerType(request.getDesignerType()));
        template.setStatus("ACTIVE");
        template.setContentJson(request.getContentJson());
        template.setCoverUrl(request.getCoverUrl());
        return templateRepository.save(template);
    }

    /**
     * 统一处理 designerType：
     * 1) 缺省（null/空串/空白）=> 默认 GENERIC_V1（新增类型永远不会作为默认值）
     * 2) 非法值 => 明确抛错
     * 3) 收口到单点，避免散落在多个入口
     * <p>模板根属性 designerType 创建后固定：本服务无模板更新入口；版本更新请求也不携带 designerType。</p>
     */
    private String resolveAndValidateDesignerType(String designerType) {
        String normalized = designerType == null ? null : designerType.trim();
        if (normalized == null || normalized.isEmpty()) {
            templateTypeRoutingService.assertEnabledCodeForCreate(DEFAULT_DESIGNER_TYPE);
            return DEFAULT_DESIGNER_TYPE;
        }
        templateTypeRoutingService.assertEnabledCodeForCreate(normalized);
        return normalized;
    }

    /**
     * 创建模板版本并落库；{@code manifest_json} 与 OSS 包内 {@code manifest.json} 是否一致取决于分支：
     * <ul>
     *   <li><b>已传 {@code package_object_key}</b>：下载 ZIP → {@link #rewriteZipManifest} → {@link #validateTemplatePackage}
     *       → 写最终 OSS key；{@code manifest_json} 取重写后的 manifest（与 OSS 一致）。</li>
     *   <li><b>未传 key 且存在模板类型默认基线包</b>：克隆基线 ZIP → 同上重写校验上传；
     *       若调用方未显式传 manifestJson，则 {@code manifest_json} 为重写结果（与 OSS 一致）。</li>
     *   <li><b>真占位</b>（未传 key、无默认基线）：无 OSS 包；{@code package_object_key} 为空，
     *       {@code manifest_json} 仅为请求体或 {@code "{}"}，<strong>不存在可对齐的 ZIP</strong>，
     *       与包内 manifest 一致须待后续 {@link #uploadTemplateVersionPackageZip} 或带 key 的创建/更新流程。</li>
     * </ul>
     * <p>设计器发布见 {@link TemplateDesignerService}（独立写入版本行与 manifest）。</p>
     */
    public TemplateVersion createTemplateVersion(Long templateId, CreateVersionRequest request) {
        Template template = templateRepository.findByIdNotDeleted(templateId)
                .orElseThrow(() -> new RuntimeException("Template not found"));

        String packageUrlIn = blankToNull(request.getPackageUrl());
        String rawPackageObjectKey = request.getPackageObjectKey();
        String manifestJsonToStore = blankToNull(request.getManifestJson());
        if (manifestJsonToStore == null) {
            // Keep preview/runtime parsing stable even for "placeholder" versions.
            manifestJsonToStore = "{}";
        }

        // Placeholder mode: allow creating a TemplateVersion without OSS package info.
        // In this mode we intentionally skip OSS download, ZIP validation, and checksum calculation.
        if (blankToNull(rawPackageObjectKey) == null) {
            // MVP fallback: if template type defines a default baseline package, clone it into this version.
            String defaultKey = resolveDefaultPackageObjectKeyForTemplate(template);
            if (StringUtils.hasText(defaultKey)) {
                String ver = request.getVersion();
                if (!StringUtils.hasText(ver)) {
                    throw new RuntimeException("version is required");
                }
                String versionSemver = ver.trim();
                byte[] defaultZip = downloadFromOss(defaultKey.trim());
                RewriteZipResult rewritten = rewriteZipManifest(defaultZip, template.getCode(), versionSemver);
                validateTemplatePackage(rewritten.getZipBytes(), template.getCode(), versionSemver);

                String calculatedChecksum = calculateSHA256(new ByteArrayInputStream(rewritten.getZipBytes()));
                String normalizedChecksum = normalizeChecksum(request.getChecksum());
                if (normalizedChecksum != null && !normalizedChecksum.equals(calculatedChecksum)) {
                    throw new RuntimeException("checksum mismatch: provided checksum does not match package bytes");
                }

                String objectKey = buildTemplatePackageObjectKey(template.getCode(), versionSemver);
                try {
                    objectStorageService.putObject(objectKey, rewritten.getZipBytes(), "application/zip");
                } catch (ObjectStorageException e) {
                    throw new RuntimeException("failed to upload package to object storage: " + e.getMessage(), e);
                }

                String storedUrl = packageUrlIn;
                if (storedUrl == null) {
                    try {
                        int minutes = Math.max(1, adminPackageUrlSignExpireMinutes);
                        storedUrl = objectStorageService.signGetUrl(objectKey, Duration.ofMinutes(minutes));
                    } catch (Exception e) {
                        log.warn("[admin] could not sign package_url (objectKey={}): {}", objectKey, e.getMessage());
                    }
                }

                // 控制台常显式传 manifestJson: "{}"（与「未传」等价）；须仍写入重写后的包内 manifest，避免 DB 与 OSS 不一致。
                if ("{}".equals(manifestJsonToStore.trim())) {
                    manifestJsonToStore = rewritten.getManifestJson() != null ? rewritten.getManifestJson() : "{}";
                }

                TemplateVersion version = new TemplateVersion();
                version.setTemplate(template);
                version.setVersion(versionSemver);
                version.setPackageUrl(storedUrl);
                version.setPackageObjectKey(objectKey);
                version.setChecksum(normalizedChecksum != null ? normalizedChecksum : calculatedChecksum);
                version.setManifestJson(manifestJsonToStore);
                version.setStatus("ACTIVE");
                version.setUsedDefaultBaselinePackage(true);
                return templateVersionRepository.save(version);
            }

            // 无 OSS 包：manifest_json 仅为请求快照或 "{}"，与 ZIP 内 manifest 的对齐在后续上传包时完成。
            TemplateVersion version = new TemplateVersion();
            version.setTemplate(template);
            version.setVersion(request.getVersion());
            version.setPackageUrl(packageUrlIn);
            version.setPackageObjectKey(null);
            version.setChecksum(normalizeChecksum(request.getChecksum()));
            version.setManifestJson(manifestJsonToStore);
            version.setStatus("ACTIVE");
            version.setUsedDefaultBaselinePackage(false);
            return templateVersionRepository.save(version);
        }

        String ossKey = resolveOssObjectKeyForAdmin(rawPackageObjectKey);
        if (ossKey == null) {
            throw new RuntimeException(
                    "package_object_key must resolve to a valid OSS object key (placeholders and unparseable values are not allowed)");
        }

        byte[] packageBytes = downloadFromOss(ossKey);
        String versionTrim = request.getVersion() != null ? request.getVersion().trim() : "";
        if (!StringUtils.hasText(versionTrim)) {
            throw new RuntimeException("version is required");
        }

        // 与默认基线分支一致：重写包内 manifest，使 versionSemver/templateCode 与请求一致，再写入版本专属 OSS key
        RewriteZipResult rewrittenUpload = rewriteZipManifest(packageBytes, template.getCode(), versionTrim);
        validateTemplatePackage(rewrittenUpload.getZipBytes(), template.getCode(), versionTrim);
        // 与 staging 上传时的 checksum 可能不一致：此处已重写 manifest，以最终 ZIP 为准
        String calculatedChecksum = calculateSHA256(new ByteArrayInputStream(rewrittenUpload.getZipBytes()));

        String finalObjectKey = buildTemplatePackageObjectKey(template.getCode(), versionTrim);
        try {
            objectStorageService.putObject(finalObjectKey, rewrittenUpload.getZipBytes(), "application/zip");
        } catch (ObjectStorageException e) {
            throw new RuntimeException("failed to upload package to object storage: " + e.getMessage(), e);
        }

        String storedUrl = packageUrlIn;
        if (storedUrl == null) {
            try {
                int minutes = Math.max(1, adminPackageUrlSignExpireMinutes);
                storedUrl = objectStorageService.signGetUrl(finalObjectKey, Duration.ofMinutes(minutes));
            } catch (Exception e) {
                log.warn("[admin] could not sign package_url (objectKey={}): {}", finalObjectKey, e.getMessage());
            }
        }

        String manifestForDb = rewrittenUpload.getManifestJson() != null
                ? rewrittenUpload.getManifestJson()
                : manifestJsonToStore;

        TemplateVersion version = new TemplateVersion();
        version.setTemplate(template);
        version.setVersion(versionTrim);
        version.setPackageUrl(storedUrl);
        version.setPackageObjectKey(finalObjectKey);
        version.setChecksum(calculatedChecksum);
        version.setManifestJson(manifestForDb);
        version.setStatus("ACTIVE");
        version.setUsedDefaultBaselinePackage(false);
        return templateVersionRepository.save(version);
    }

    /**
     * Read manifest.json from template type default baseline package for a template.
     * Used by admin console as a read-only helper.
     */
    @Transactional(readOnly = true)
    public DefaultBaselineManifestDto getTemplateDefaultBaselineManifest(Long templateId) {
        Template template = templateRepository.findByIdNotDeleted(templateId)
                .orElseThrow(() -> new RuntimeException("Template not found"));
        String designerType = blankToNull(template.getDesignerType());
        if (designerType == null) {
            throw new RuntimeException("Template designerType is empty");
        }
        TemplateType tt = templateTypeRepository.findByCodeAndNotDeleted(designerType)
                .orElseThrow(() -> new RuntimeException("Template type not found for designerType: " + designerType));
        String key = blankToNull(tt.getDefaultPackageObjectKey());
        if (key == null) {
            throw new RuntimeException("Template type default package is not configured");
        }

        byte[] zipBytes = downloadFromOss(key);
        String manifestJson = extractManifestJsonFromZip(zipBytes);

        DefaultBaselineManifestDto out = new DefaultBaselineManifestDto();
        out.setTemplateId(templateId);
        out.setDesignerType(designerType);
        out.setPackageObjectKey(key);
        out.setDefaultPackageChecksum(blankToNull(tt.getDefaultPackageChecksum()));
        out.setManifestJson(manifestJson);
        return out;
    }

    private String resolveDefaultPackageObjectKeyForTemplate(Template template) {
        if (template == null || !StringUtils.hasText(template.getDesignerType())) {
            return null;
        }
        TemplateType tt = templateTypeRepository.findByCodeAndNotDeleted(template.getDesignerType().trim()).orElse(null);
        if (tt == null) {
            return null;
        }
        String k = tt.getDefaultPackageObjectKey();
        return StringUtils.hasText(k) ? k.trim() : null;
    }

    /**
     * Rewrite manifest.json inside a template package zip:
     * - templateCode := newTemplateCode
     * - versionSemver (or legacy version) := newVersionSemver
     * Keep all other entries untouched.
     */
    private RewriteZipResult rewriteZipManifest(byte[] zipBytes, String newTemplateCode, String newVersionSemver) {
        if (zipBytes == null || zipBytes.length == 0) {
            throw new RuntimeException("package zip is empty");
        }
        try {
            ByteArrayOutputStream baos = new ByteArrayOutputStream(zipBytes.length + 1024);
            String rewrittenManifestJson = null;
            boolean foundManifest = false;

            try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(zipBytes));
                 ZipOutputStream zos = new ZipOutputStream(baos)) {
                ZipEntry entry;
                while ((entry = zis.getNextEntry()) != null) {
                    String name = entry.getName();
                    if ("manifest.json".equals(name)) {
                        foundManifest = true;
                        String text = new String(zis.readAllBytes());
                        JsonNode node = (text == null || text.isBlank()) ? null : objectMapper.readTree(text);
                        if (node == null || !node.isObject()) {
                            throw new RuntimeException("invalid manifest.json: root must be object");
                        }
                        // rewrite fields
                        ((com.fasterxml.jackson.databind.node.ObjectNode) node).put("templateCode", newTemplateCode);
                        ((com.fasterxml.jackson.databind.node.ObjectNode) node).put("versionSemver", newVersionSemver);
                        // legacy compatibility field
                        ((com.fasterxml.jackson.databind.node.ObjectNode) node).put("version", newVersionSemver);

                        rewrittenManifestJson = objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(node);

                        ZipEntry out = new ZipEntry("manifest.json");
                        zos.putNextEntry(out);
                        zos.write(rewrittenManifestJson.getBytes());
                        zos.closeEntry();
                    } else {
                        ZipEntry out = new ZipEntry(name);
                        zos.putNextEntry(out);
                        zos.write(zis.readAllBytes());
                        zos.closeEntry();
                    }
                }
            }
            if (!foundManifest) {
                throw new RuntimeException("invalid package: missing manifest.json");
            }
            RewriteZipResult res = new RewriteZipResult();
            res.setZipBytes(baos.toByteArray());
            res.setManifestJson(rewrittenManifestJson);
            return res;
        } catch (RuntimeException re) {
            throw re;
        } catch (Exception e) {
            throw new RuntimeException("failed to rewrite package manifest: " + e.getMessage(), e);
        }
    }

    @Data
    private static class RewriteZipResult {
        private byte[] zipBytes;
        private String manifestJson;
    }

    private String extractManifestJsonFromZip(byte[] packageBytes) {
        if (packageBytes == null || packageBytes.length == 0) {
            throw new RuntimeException("package zip is empty");
        }
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(packageBytes))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                if ("manifest.json".equals(entry.getName())) {
                    String text = new String(zis.readAllBytes());
                    if (!StringUtils.hasText(text)) {
                        throw new RuntimeException("invalid package: manifest.json is empty");
                    }
                    try {
                        JsonNode node = objectMapper.readTree(text);
                        return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(node);
                    } catch (Exception e) {
                        throw new RuntimeException("invalid manifest.json: " + e.getMessage(), e);
                    }
                }
            }
        } catch (IOException e) {
            throw new RuntimeException("invalid package zip: " + e.getMessage(), e);
        }
        throw new RuntimeException("invalid package: missing manifest.json");
    }

    @Data
    public static class DefaultBaselineManifestDto {
        private Long templateId;
        private String designerType;
        private String packageObjectKey;
        private String defaultPackageChecksum;
        private String manifestJson;
    }

    /**
     * 仅将 ZIP 上传到 OSS（不写 {@link TemplateVersion}）。返回 key + checksum，供随后
     * {@link #createTemplateVersion} 只传 {@code package_object_key}、{@code checksum}（及 version、manifest 等）。
     * <p>与 {@link #createTemplateVersion} 一致：写入 OSS 前对包内 {@code manifest.json} 执行
     * {@link #rewriteZipManifest}，使 {@code templateCode}、{@code versionSemver}/{@code version} 与当前模板及请求版本对齐；
     * 返回的 checksum 为<strong>重写后</strong>字节的 SHA-256（可能与客户端对原 ZIP 计算的校验和不同）。</p>
     * <p><b>不写库</b>：不读、不写 {@code template_versions.manifest_json}；该行由后续 {@link #createTemplateVersion} 或换包接口更新。</p>
     */
    public PackageUploadResult uploadTemplatePackageZipStaging(Long templateId, String versionSemver, byte[] zipBytes) {
        if (zipBytes == null || zipBytes.length == 0) {
            throw new RuntimeException("package zip is empty");
        }
        Template template = templateRepository.findByIdNotDeleted(templateId)
                .orElseThrow(() -> new RuntimeException("Template not found"));
        if (versionSemver == null || versionSemver.isBlank()) {
            throw new RuntimeException("version is required");
        }
        String ver = versionSemver.trim();
        RewriteZipResult rewritten = rewriteZipManifest(zipBytes, template.getCode(), ver);
        validateTemplatePackage(rewritten.getZipBytes(), template.getCode(), ver);
        String calculatedChecksum = calculateSHA256(new ByteArrayInputStream(rewritten.getZipBytes()));
        String objectKey = buildTemplatePackageObjectKey(template.getCode(), ver);
        try {
            objectStorageService.putObject(objectKey, rewritten.getZipBytes(), "application/zip");
        } catch (ObjectStorageException e) {
            throw new RuntimeException("failed to upload package to object storage: " + e.getMessage(), e);
        }
        PackageUploadResult out = new PackageUploadResult();
        out.setPackageObjectKey(objectKey);
        out.setChecksum(calculatedChecksum);
        return out;
    }

    /**
     * 管理端上传模板包 ZIP → OSS，并回写 {@link TemplateVersion} 的 {@code package_object_key}、
     * {@code package_url}（预签名，失败则仅 key/checksum）、{@code checksum}；
     * 必要时回写 {@code manifest_json}（来自重写后的 manifest）。
     * <p>写入前对包执行 {@link #rewriteZipManifest}，使包内 {@code templateCode}、版本字段与该模板及本版本行一致，
     * 与 {@link #createTemplateVersion} / {@link #uploadTemplatePackageZipStaging} 行为对齐。</p>
     */
    @Transactional
    public TemplateVersion uploadTemplateVersionPackageZip(Long templateId, Long versionId, byte[] zipBytes) {
        if (zipBytes == null || zipBytes.length == 0) {
            throw new RuntimeException("package zip is empty");
        }
        Template template = templateRepository.findByIdNotDeleted(templateId)
                .orElseThrow(() -> new RuntimeException("Template not found"));
        TemplateVersion version = templateVersionRepository.findById(versionId)
                .orElseThrow(() -> new RuntimeException("Template version not found"));
        if (!version.getTemplate().getId().equals(templateId)) {
            throw new RuntimeException("Template version does not belong to the specified template");
        }

        String versionTrim = version.getVersion() != null ? version.getVersion().trim() : "";
        RewriteZipResult rewritten = rewriteZipManifest(zipBytes, template.getCode(), versionTrim);
        validateTemplatePackage(rewritten.getZipBytes(), template.getCode(), versionTrim);
        String calculatedChecksum = calculateSHA256(new ByteArrayInputStream(rewritten.getZipBytes()));
        String objectKey = buildTemplatePackageObjectKey(template.getCode(), versionTrim);

        try {
            objectStorageService.putObject(objectKey, rewritten.getZipBytes(), "application/zip");
        } catch (ObjectStorageException e) {
            throw new RuntimeException("failed to upload package to object storage: " + e.getMessage(), e);
        }

        String signedUrl = null;
        try {
            int minutes = Math.max(1, adminPackageUrlSignExpireMinutes);
            signedUrl = objectStorageService.signGetUrl(objectKey, Duration.ofMinutes(minutes));
        } catch (Exception e) {
            log.warn("[admin] could not sign package_url after upload (objectKey={}): {}", objectKey, e.getMessage());
        }

        version.setPackageObjectKey(objectKey);
        version.setPackageUrl(signedUrl);
        version.setChecksum(calculatedChecksum);
        if (rewritten.getManifestJson() != null) {
            version.setManifestJson(rewritten.getManifestJson());
        }
        return templateVersionRepository.save(version);
    }

    private String buildTemplatePackageObjectKey(String templateCode, String versionSemver) {
        String prefix =
                (templatePackageKeyPrefix == null || templatePackageKeyPrefix.isBlank())
                        ? "templates"
                        : templatePackageKeyPrefix.trim();
        while (prefix.startsWith("/")) {
            prefix = prefix.substring(1);
        }
        while (prefix.endsWith("/")) {
            prefix = prefix.substring(0, prefix.length() - 1);
        }
        String code = sanitizeKeySegment(templateCode);
        String ver = sanitizeKeySegment(versionSemver);
        return prefix + "/" + code + "/" + ver + "/package.zip";
    }

    private static String sanitizeKeySegment(String raw) {
        if (raw == null || raw.isBlank()) {
            return "unknown";
        }
        return raw.replaceAll("[^a-zA-Z0-9._-]", "_");
    }

    public List<TemplateVersion> listTemplateVersions(Long templateId) {
        // 验证模板是否存在（不包括已删除的）
        templateRepository.findByIdNotDeleted(templateId)
                .orElseThrow(() -> new RuntimeException("Template not found"));
        
        // 返回该模板的所有版本，按 id 降序排列（最新的在前）
        return templateVersionRepository.findByTemplateIdOrderByIdDesc(templateId);
    }

    @Transactional
    public TemplateVersion updateTemplateVersion(Long templateId, Long versionId, UpdateVersionRequest request) {
        // 验证模板是否存在（不包括已删除的）
        templateRepository.findByIdNotDeleted(templateId)
                .orElseThrow(() -> new RuntimeException("Template not found"));
        
        // 获取版本
        TemplateVersion version = templateVersionRepository.findById(versionId)
                .orElseThrow(() -> new RuntimeException("Template version not found"));
        
        // 验证版本属于该模板
        if (!version.getTemplate().getId().equals(templateId)) {
            throw new RuntimeException("Template version does not belong to the specified template");
        }
        
        // 更新允许编辑的字段（version 不可编辑）
        if (request.getPackageUrl() != null) {
            version.setPackageUrl(request.getPackageUrl());
        }
        if (request.getPackageObjectKey() != null) {
            version.setPackageObjectKey(request.getPackageObjectKey());
        }
        if (request.getChecksum() != null) {
            version.setChecksum(request.getChecksum());
        }
        if (request.getManifestJson() != null) {
            version.setManifestJson(request.getManifestJson());
        }
        
        return templateVersionRepository.save(version);
    }

    @Transactional
    public void deleteTemplateVersion(Long templateId, Long versionId) {
        // 验证模板是否存在（不包括已删除的）
        templateRepository.findByIdNotDeleted(templateId)
                .orElseThrow(() -> new RuntimeException("Template not found"));
        
        // 获取版本
        TemplateVersion version = templateVersionRepository.findById(versionId)
                .orElseThrow(() -> new RuntimeException("Template version not found"));
        
        // 验证版本属于该模板
        if (!version.getTemplate().getId().equals(templateId)) {
            throw new RuntimeException("Template version does not belong to the specified template");
        }
        
        // 检查是否为 ACTIVE 状态
        if ("ACTIVE".equals(version.getStatus())) {
            throw new RuntimeException("Cannot delete ACTIVE version. Please set another version as ACTIVE first.");
        }
        
        // 检查是否被 activity_templates 引用
        if (activityTemplateRepository.existsByTemplateVersionId(versionId)) {
            long count = activityTemplateRepository.countByTemplateVersionId(versionId);
            throw new RuntimeException(
                String.format("Cannot delete template version because it is being used by %d activity(ies). " +
                    "Please remove it from all activities first.", count)
            );
        }
        
        // 物理删除
        templateVersionRepository.delete(version);
    }

    @Transactional
    public TemplateVersion activateTemplateVersion(Long templateId, Long versionId) {
        // 验证模板是否存在（不包括已删除的）
        templateRepository.findByIdNotDeleted(templateId)
                .orElseThrow(() -> new RuntimeException("Template not found"));
        
        // 获取版本
        TemplateVersion version = templateVersionRepository.findById(versionId)
                .orElseThrow(() -> new RuntimeException("Template version not found"));
        
        // 验证版本属于该模板
        if (!version.getTemplate().getId().equals(templateId)) {
            throw new RuntimeException("Template version does not belong to the specified template");
        }
        
        // 将该模板下所有版本重置状态：
        // - 当前 ACTIVE（且不是目标版本）=> ROLLBACK（作为可回滚基线）
        // - 其余非目标版本 => INACTIVE
        List<TemplateVersion> allVersions = templateVersionRepository.findByTemplateIdOrderByIdDesc(templateId);
        for (TemplateVersion v : allVersions) {
            if (v.getId().equals(versionId)) {
                continue;
            }
            if ("ACTIVE".equals(v.getStatus())) {
                v.setStatus("ROLLBACK");
            } else {
                v.setStatus("INACTIVE");
            }
        }
        templateVersionRepository.saveAll(allVersions);
        
        // 将目标版本设为 ACTIVE
        version.setStatus("ACTIVE");
        return templateVersionRepository.save(version);
    }

    /**
     * 为 {@code package_object_key} 为空、{@code package_url} 为可解析 http(s) 的模板版本行补全 key（与设备侧从 URL 推导 path 的规则一致）。
     * <p>默认跳过 path 中不含 {@code '/'} 的推导结果（如仅 {@code package.zip}），除非 {@code allowSingleSegmentKey=true}。</p>
     *
     * @param dryRun                   {@code true} 时不写库，仅返回拟变更
     * @param allowSingleSegmentKey   {@code true} 时允许单段 path 也写入（慎用）
     */
    @Transactional
    public PackageObjectKeyBackfillResult backfillMissingPackageObjectKeys(
            boolean dryRun, boolean allowSingleSegmentKey) {
        List<TemplateVersion> all = templateVersionRepository.findAll();
        PackageObjectKeyBackfillResult out = new PackageObjectKeyBackfillResult();
        out.setDryRun(dryRun);
        out.setAllowSingleSegmentKey(allowSingleSegmentKey);
        out.setExamined(all.size());
        List<PackageObjectKeyBackfillItem> items = new ArrayList<>();

        for (TemplateVersion v : all) {
            PackageObjectKeyBackfillItem row = new PackageObjectKeyBackfillItem();
            row.setTemplateVersionId(v.getId());
            if (v.getTemplate() != null) {
                row.setTemplateId(v.getTemplate().getId());
                row.setTemplateCode(v.getTemplate().getCode());
            }
            row.setVersionSemver(v.getVersion());
            row.setSourcePackageUrl(v.getPackageUrl());

            String existing = normalizeStoredPackageObjectKey(v.getPackageObjectKey());
            if (StringUtils.hasText(existing)) {
                row.setOutcome("SKIPPED_ALREADY_HAS_KEY");
                items.add(row);
                continue;
            }
            String url = v.getPackageUrl();
            if (!StringUtils.hasText(url)) {
                row.setOutcome("SKIPPED_NO_PACKAGE_URL");
                items.add(row);
                continue;
            }
            String derived = TemplatePackageKeyUtil.extractPathFromHttpUrl(url.trim());
            if (!StringUtils.hasText(derived)) {
                row.setOutcome("SKIPPED_UNPARSABLE_URL");
                items.add(row);
                continue;
            }
            if (!allowSingleSegmentKey && !derived.contains("/")) {
                row.setDerivedPackageObjectKey(derived);
                row.setOutcome("SKIPPED_SINGLE_SEGMENT_PATH");
                items.add(row);
                continue;
            }
            row.setDerivedPackageObjectKey(derived);
            if (dryRun) {
                row.setOutcome("WOULD_UPDATE");
            } else {
                v.setPackageObjectKey(derived);
                templateVersionRepository.save(v);
                row.setOutcome("UPDATED");
            }
            items.add(row);
        }

        out.setItems(items);
        out.setWouldUpdateCount((int) items.stream().filter(i -> "WOULD_UPDATE".equals(i.getOutcome())).count());
        out.setUpdatedCount((int) items.stream().filter(i -> "UPDATED".equals(i.getOutcome())).count());
        return out;
    }

    @Data
    public static class CreateTemplateRequest {
        private String code;
        private String name;
        private String description;
        private String type;
        private String designerType;
        private String contentJson;
        private String coverUrl;
    }

    @Data
    public static class CreateVersionRequest {
        private String version;
        /**
         * 可选；未传时创建成功后尽量用 OSS key 生成预签名 URL 写入 {@code template_versions.package_url}（该列保留供老客户端与运维查看）。
         */
        private String packageUrl;
        /** 必填（非空白），且须能解析为 OSS object key（非 PENDING 等占位）。 */
        private String packageObjectKey;
        private String checksum;
        private String manifestJson;
    }

    /** 先 {@link #uploadTemplatePackageZipStaging} 后创建版本时，接口返回的 key 与 SHA-256。 */
    @Data
    public static class PackageUploadResult {
        private String packageObjectKey;
        private String checksum;
    }

    @Transactional
    public void deleteTemplate(Long id) {
        Template template = templateRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Template not found"));
        
        // 如果已经删除，幂等返回
        if (template.getDeletedAt() != null) {
            return;
        }
        
        // 软删除：设置 deletedAt
        template.setDeletedAt(LocalDateTime.now());
        templateRepository.save(template);
    }

    @Transactional
    public void restoreTemplate(Long id) {
        Template template = templateRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Template not found"));
        
        // 如果未删除，直接返回
        if (template.getDeletedAt() == null) {
            return;
        }
        
        // 恢复：清除 deletedAt
        template.setDeletedAt(null);
        templateRepository.save(template);
    }

    @Data
    public static class UpdateVersionRequest {
        /**
         * 可更新持久化/预签名 URL；对应库列保留，供老客户端与运维查看。维护包位置时优先 {@link #packageObjectKey} 或 {@code package-zip} 上传。
         */
        private String packageUrl;
        private String packageObjectKey;
        private String checksum;
        private String manifestJson;
    }

    @Data
    public static class PackageObjectKeyBackfillItem {
        private Long templateVersionId;
        private Long templateId;
        private String templateCode;
        private String versionSemver;
        private String sourcePackageUrl;
        private String derivedPackageObjectKey;
        /**
         * WOULD_UPDATE / UPDATED / SKIPPED_ALREADY_HAS_KEY / SKIPPED_NO_PACKAGE_URL /
         * SKIPPED_UNPARSABLE_URL / SKIPPED_SINGLE_SEGMENT_PATH
         */
        private String outcome;
    }

    @Data
    public static class PackageObjectKeyBackfillResult {
        private boolean dryRun;
        private boolean allowSingleSegmentKey;
        private int examined;
        private int wouldUpdateCount;
        private int updatedCount;
        private List<PackageObjectKeyBackfillItem> items = new ArrayList<>();
    }

    private String normalizeChecksum(String checksum) {
        if (checksum == null) {
            return null;
        }
        String trimmed = checksum.trim().toLowerCase();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String blankToNull(String s) {
        if (s == null) {
            return null;
        }
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    /** 占位：可空、空白、{@code PENDING}、{@code __PENDING__}（忽略大小写）均不当作 OSS object key。 */
    private static boolean isPlaceholderPackageObjectKey(String trimmedNonEmpty) {
        return "PENDING".equalsIgnoreCase(trimmedNonEmpty) || "__PENDING__".equalsIgnoreCase(trimmedNonEmpty);
    }

    /**
     * 从请求中的 package_object_key 解析出可用于 OSS 的 key；占位或无法解析则 null。
     * http(s) 时取 path 去掉前导 /。
     */
    private static String resolveOssObjectKeyForAdmin(String raw) {
        if (raw == null) {
            return null;
        }
        String t = raw.trim();
        if (t.isEmpty() || isPlaceholderPackageObjectKey(t)) {
            return null;
        }
        if (t.startsWith("http://") || t.startsWith("https://")) {
            String path = TemplatePackageKeyUtil.extractPathFromHttpUrl(t);
            return (path == null || path.isBlank()) ? null : path;
        }
        return t;
    }

    private static String normalizeStoredPackageObjectKey(String raw) {
        if (raw == null) {
            return null;
        }
        String t = raw.trim();
        return t.isEmpty() ? null : t;
    }

    /** 按 object key 经对象存储 SDK 拉取 ZIP（与 {@link ObjectStorageService#getObject} 一致）。 */
    private byte[] downloadFromOss(String objectKey) {
        try {
            return objectStorageService.getObject(objectKey);
        } catch (ObjectStorageException e) {
            throw new RuntimeException("failed to load package from OSS (SDK): " + e.getMessage(), e);
        }
    }

    /**
     * 校验模板 ZIP 结构及 manifest 与期望模板/版本的一致性。
     * <ul>
     *   <li>{@code manifest.versionSemver} 或旧字段 {@code version}：<b>若存在且非空</b>，须与 {@code expectedVersion} 相等；若为 null/缺失则不比对。</li>
     *   <li>{@code templateCode}：若存在须与 {@code expectedTemplateCode} 相等。</li>
     * </ul>
     * <p><b>各入口与 {@code templateCode}：</b></p>
     * <ul>
     *   <li>{@link #createTemplateVersion}（含默认基线克隆、客户端已传 {@code package_object_key}）：
     *       先 {@link #rewriteZipManifest} 再调用本方法，包内与 DB 模板编码一致。</li>
     *   <li>{@link #uploadTemplatePackageZipStaging}、{@link #uploadTemplateVersionPackageZip}：同上，先重写再校验。</li>
     *   <li>设计器发布等非本类流程：由 {@link TemplateDesignerService} / export 侧保证模板编码，不在此函数内。</li>
     *   <li>真占位版本（无 OSS 包）不会调用本方法。</li>
     * </ul>
     */
    private void validateTemplatePackage(byte[] packageBytes, String expectedTemplateCode, String expectedVersion) {
        Set<String> names = new HashSet<>();
        String manifestText = null;
        String rulesText = null;
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(packageBytes))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                String name = entry.getName();
                names.add(name);
                if ("manifest.json".equals(name)) {
                    manifestText = new String(zis.readAllBytes());
                } else if ("rules.json".equals(name)) {
                    rulesText = new String(zis.readAllBytes());
                }
            }
        } catch (IOException e) {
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

        if (manifestText != null && !manifestText.isBlank()) {
            try {
                JsonNode manifest = objectMapper.readTree(manifestText);
                String templateCode = textOrNull(manifest, "templateCode");
                String versionSemver = textOrNull(manifest, "versionSemver");
                if (versionSemver == null) {
                    versionSemver = textOrNull(manifest, "version");
                }
                if (templateCode != null && !templateCode.equals(expectedTemplateCode)) {
                    throw new RuntimeException("manifest templateCode mismatch");
                }
                if (versionSemver != null && !versionSemver.equals(expectedVersion)) {
                    throw new RuntimeException("manifest version mismatch");
                }
            } catch (Exception e) {
                if (e instanceof RuntimeException) {
                    throw (RuntimeException) e;
                }
                throw new RuntimeException("invalid manifest.json: " + e.getMessage(), e);
            }
        }

        validateRulesSchema(rulesText);
    }

    private String textOrNull(JsonNode node, String field) {
        if (node == null || node.get(field) == null || node.get(field).isNull()) {
            return null;
        }
        return node.get(field).asText();
    }

    private void requireEntry(Set<String> names, String requiredFile) {
        if (!names.contains(requiredFile)) {
            throw new RuntimeException("invalid package: missing " + requiredFile);
        }
    }

    private void validateRulesSchema(String rulesText) {
        if (rulesText == null || rulesText.isBlank()) {
            throw new RuntimeException("invalid package: rules.json is empty");
        }
        try {
            JsonNode rules = objectMapper.readTree(rulesText);
            if (rules == null || !rules.isObject()) {
                throw new RuntimeException("invalid rules.json: root must be object");
            }

            JsonNode steps = rules.get("steps");
            if (steps != null && !steps.isNull()) {
                if (!steps.isArray()) {
                    throw new RuntimeException("invalid rules.json: steps must be array");
                }
                for (int i = 0; i < steps.size(); i++) {
                    JsonNode step = steps.get(i);
                    if (textOrNull(step, "capability") == null) {
                        throw new RuntimeException("invalid rules.json: steps[" + i + "].capability is required");
                    }
                    JsonNode prefer = step.get("prefer");
                    if (prefer != null && !prefer.isNull() && !prefer.isArray()) {
                        throw new RuntimeException("invalid rules.json: steps[" + i + "].prefer must be array");
                    }
                    JsonNode timeoutMs = step.get("timeoutMs");
                    if (timeoutMs != null && !timeoutMs.isNull() && !timeoutMs.isNumber()) {
                        throw new RuntimeException("invalid rules.json: steps[" + i + "].timeoutMs must be number");
                    }
                    JsonNode hintParams = step.get("hintParams");
                    if (hintParams != null && !hintParams.isNull() && !hintParams.isObject()) {
                        throw new RuntimeException("invalid rules.json: steps[" + i + "].hintParams must be object");
                    }
                }
                return;
            }

            // legacy compatibility: accept segmentation/ai style rules
            if (rules.get("segmentation") != null || rules.get("ai") != null) {
                return;
            }
            throw new RuntimeException("invalid rules.json: missing steps[] or legacy segmentation/ai blocks");
        } catch (RuntimeException re) {
            throw re;
        } catch (Exception e) {
            throw new RuntimeException("invalid rules.json: " + e.getMessage(), e);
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
}
