package com.mg.platform.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.mg.platform.domain.Template;
import com.mg.platform.domain.TemplateBuild;
import com.mg.platform.domain.TemplateDraft;
import com.mg.platform.domain.TemplateDraftAsset;
import com.mg.platform.domain.TemplateVersion;
import com.mg.platform.repo.TemplateBuildRepository;
import com.mg.platform.repo.TemplateDraftAssetRepository;
import com.mg.platform.repo.TemplateDraftRepository;
import com.mg.platform.repo.TemplateRepository;
import com.mg.platform.common.dto.DesignerDraftResumeDto;
import com.mg.platform.repo.TemplateVersionRepository;
import com.mg.platform.storage.ObjectStorageException;
import com.mg.platform.storage.ObjectStorageService;
import com.mg.platform.service.designer.type.DesignerManifestSupport;
import com.mg.platform.service.designer.type.TemplateTypeRegistry;
import com.mg.platform.service.designer.type.TemplateTypeRuntimeContext;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.io.*;
import java.net.URI;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

@Service
@RequiredArgsConstructor
@Slf4j
public class TemplateDesignerService {

    private final TemplateDraftRepository draftRepository;
    private final TemplateDraftAssetRepository assetRepository;
    private final TemplateBuildRepository buildRepository;
    private final TemplateRepository templateRepository;
    private final TemplateVersionRepository versionRepository;
    private final AdminService adminService;
    private final ObjectStorageService objectStorageService;
    private final RestTemplate restTemplate;
    private final TemplateDesignerExportService exportService;
    private final TemplateTypeRoutingService templateTypeRoutingService;
    private final TemplateTypeRegistry templateTypeRegistry;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${designer.storage.base-path:./storage/designer}")
    private String storageBasePath;

    @Value("${designer.pipeline.url:http://localhost:9002}")
    private String pipelineBaseUrl;

    @Value("${oss.designer-preview-key-prefix:designer/previews}")
    private String designerPreviewKeyPrefix;

    @Value("${oss.sign-expire-minutes.designer-preview:60}")
    private int designerPreviewSignExpireMinutes;

    @Value("${oss.template-package-key-prefix:templates}")
    private String templatePackageKeyPrefix;

    @Value("${oss.sign-expire-minutes.designer-package-url:10080}")
    private int designerPackageUrlSignExpireMinutes;

    @Transactional(rollbackFor = Exception.class)
    public TemplateDraft createDraft(CreateDraftRequest request) {
        Template template = templateRepository.findByIdNotDeleted(request.getTemplateId())
                .orElseThrow(() -> new RuntimeException("Template not found"));

        TemplateVersion baseVersion = null;
        if (request.getBaseVersionId() != null) {
            baseVersion = versionRepository.findById(request.getBaseVersionId())
                    .orElseThrow(() -> new RuntimeException("Base version not found"));
            if (!baseVersion.getTemplate().getId().equals(template.getId())) {
                throw new RuntimeException("Base version does not belong to the specified template");
            }
        }

        Long copyFrom = request.getCopyAssetsFromDraftId();
        if (copyFrom != null) {
            assertCopyAssetsSource(copyFrom, template.getId(), baseVersion != null ? baseVersion.getId() : null);
        }

        TemplateDraft draft = new TemplateDraft();
        draft.setTemplate(template);
        draft.setBaseVersion(baseVersion);
        draft.setEditorType(request.getEditorType());
        draft.setSchemaVersion(request.getSchemaVersion());
        draft.setEditorStateJson(request.getEditorStateJson());
        draft.setStatus("DRAFT");

        TemplateDraft saved = draftRepository.save(draft);

        if (copyFrom != null) {
            try {
                copyDraftAssetDirectory(copyFrom, saved.getId());
                String rewritten = rewriteDesignerAssetPathsInJson(saved.getEditorStateJson(), copyFrom, saved.getId());
                if (rewritten != null && !rewritten.equals(saved.getEditorStateJson())) {
                    saved.setEditorStateJson(rewritten);
                    saved = draftRepository.save(saved);
                }
            } catch (IOException e) {
                throw new RuntimeException("Failed to copy draft assets: " + e.getMessage(), e);
            }
        }

        return saved;
    }

    private void assertCopyAssetsSource(Long sourceDraftId, Long templateId, Long baseVersionId) {
        TemplateDraft src = draftRepository.findById(sourceDraftId)
                .orElseThrow(() -> new RuntimeException("copyAssetsFromDraftId: source draft not found"));
        String st = src.getStatus() != null ? src.getStatus().trim() : "";
        if (!"DRAFT".equalsIgnoreCase(st) && !"PUBLISHED".equalsIgnoreCase(st)) {
            throw new RuntimeException("copyAssetsFromDraftId: source draft must be DRAFT or PUBLISHED");
        }
        if (!src.getTemplate().getId().equals(templateId)) {
            throw new RuntimeException("copyAssetsFromDraftId: source draft does not belong to template");
        }
        if (baseVersionId != null) {
            Long srcBaseId = src.getBaseVersion() != null ? src.getBaseVersion().getId() : null;
            if (srcBaseId == null || !srcBaseId.equals(baseVersionId)) {
                // 已发布快照仍可能指向「发布时的旧基线」；克隆到当前 TemplateVersion 时需允许跨基线复制资源与 JSON
                if (!"PUBLISHED".equalsIgnoreCase(st)) {
                    throw new RuntimeException("copyAssetsFromDraftId: source draft base version mismatch");
                }
            }
        }
    }

    /**
     * 将 {@code storage/designer/assets/{sourceDraftId}} 下文件复制到 {@code .../{targetDraftId}}，
     * 供克隆草稿后预览/发布仍能找到本地上传资源。
     */
    private void copyDraftAssetDirectory(Long sourceDraftId, Long targetDraftId) throws IOException {
        Path src = Paths.get(storageBasePath, "assets", sourceDraftId.toString()).normalize();
        Path dstRoot = Paths.get(storageBasePath, "assets", targetDraftId.toString()).normalize();
        if (!Files.isDirectory(src)) {
            return;
        }
        Files.walkFileTree(src, new SimpleFileVisitor<Path>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) throws IOException {
                Path rel = src.relativize(dir);
                Path targetDir = rel.getNameCount() == 0 ? dstRoot : dstRoot.resolve(rel);
                Files.createDirectories(targetDir);
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                Path rel = src.relativize(file);
                Path targetFile = dstRoot.resolve(rel);
                Files.createDirectories(targetFile.getParent());
                Files.copy(file, targetFile, StandardCopyOption.REPLACE_EXISTING);
                return FileVisitResult.CONTINUE;
            }
        });
    }

    /** 将 editorStateJson 字符串中的 /storage/designer/assets/{fromId}/ 替换为 {toId}/ */
    static String rewriteDesignerAssetPathsInJson(String editorStateJson, Long fromDraftId, Long toDraftId) {
        if (editorStateJson == null || fromDraftId == null || toDraftId == null) {
            return editorStateJson;
        }
        String from = "/storage/designer/assets/" + fromDraftId + "/";
        String to = "/storage/designer/assets/" + toDraftId + "/";
        return editorStateJson.replace(from, to);
    }

    public TemplateDraft getDraft(Long id) {
        return draftRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Draft not found"));
    }

    /**
     * 按模板 + 基线版本查找最近更新的草稿（默认 status=DRAFT），供设计器恢复未发布编辑。
     */
    public Optional<DesignerDraftResumeDto> findLatestDraftByTemplateAndBaseVersion(
            Long templateId,
            Long baseVersionId,
            String status
    ) {
        String st = (status == null || status.isBlank()) ? "DRAFT" : status.trim();
        return draftRepository
                .findFirstByTemplate_IdAndBaseVersion_IdAndStatusOrderByUpdatedAtDesc(
                        templateId, baseVersionId, st
                )
                .map(this::toResumeDto);
    }

    /**
     * 同模板、指定状态（如 PUBLISHED）下最近更新的一条，<b>忽略</b> {@code base_version_id}。
     * 用于 ACTIVE 只读页「克隆到草稿」：发布后旧快照仍指向旧基线 id 时仍能命中。
     */
    public Optional<DesignerDraftResumeDto> findLatestDraftByTemplateAndStatus(Long templateId, String status) {
        if (templateId == null) {
            return Optional.empty();
        }
        String st = (status == null || status.isBlank()) ? "DRAFT" : status.trim();
        return draftRepository
                .findFirstByTemplate_IdAndStatusOrderByUpdatedAtDesc(templateId, st)
                .map(this::toResumeDto);
    }

    private DesignerDraftResumeDto toResumeDto(TemplateDraft draft) {
        TemplateVersion bv = draft.getBaseVersion();
        boolean pkg = bv != null && hasBasePackageSource(bv);
        return new DesignerDraftResumeDto(
                draft.getId(),
                draft.getEditorStateJson(),
                pkg,
                draft.getUpdatedAt()
        );
    }

    @Transactional
    public TemplateDraft updateDraft(Long id, UpdateDraftRequest request) {
        TemplateDraft draft = draftRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Draft not found"));

        if (request.getEditorStateJson() != null) {
            draft.setEditorStateJson(request.getEditorStateJson());
        }
        if (request.getStatus() != null) {
            draft.setStatus(request.getStatus());
        }

        return draftRepository.save(draft);
    }

    @Transactional
    public TemplateDraftAsset uploadAsset(Long draftId, MultipartFile file) throws IOException {
        TemplateDraft draft = draftRepository.findById(draftId)
                .orElseThrow(() -> new RuntimeException("Draft not found"));

        // 计算 SHA256
        String sha256 = calculateSHA256(file.getInputStream());

        // 保存文件
        String storageUrl = saveFile(file, draftId);

        // 创建资产记录
        TemplateDraftAsset asset = new TemplateDraftAsset();
        asset.setDraft(draft);
        asset.setStorageUrl(storageUrl);
        asset.setSha256(sha256);
        asset.setMetaJson("{}"); // 可以后续扩展

        return assetRepository.save(asset);
    }

    public List<TemplateDraftAsset> listAssets(Long draftId) {
        return assetRepository.findByDraftId(draftId);
    }

    public PreviewResponse previewDraft(Long draftId) throws IOException {
        TemplateDraft draft = draftRepository.findById(draftId)
                .orElseThrow(() -> new RuntimeException("Draft not found"));

        TemplateVersion baseVersion = draft.getBaseVersion();
        if (baseVersion == null || !hasBasePackageSource(baseVersion)) {
            throw new RuntimeException("Base version requires package_object_key (OSS) or package_url for preview");
        }

        byte[] baseZipBytes = downloadBaseVersionZip(baseVersion);

        // 调用 ExportService，根据 editor_state_json 生成新的 ZIP
        String editorType = draft.getTemplate().getDesignerType();
        String templateCode = draft.getTemplate().getCode();
        String versionSemver = "preview-" + draftId;

        byte[] outZipBytes = exportService.exportZip(
                editorType,
                templateCode,
                versionSemver,
                baseZipBytes,
                draft.getEditorStateJson()
        );

        // 计算 SHA256
        String sha256 = calculateSHA256(new ByteArrayInputStream(outZipBytes));
        validatePublishedZip(outZipBytes, templateCode, versionSemver);

        // 预览：pipeline 用短 TTL 预签名 URL（或 dev 下本地路径）；不写 template_versions / build
        String previewDownloadUrl =
                resolvePreviewPipelineDownloadUrl(outZipBytes, templateCode, versionSemver, draftId);

        String previewUrl = callPipelinePreview(draft, previewDownloadUrl, sha256);

        return new PreviewResponse(previewUrl);
    }

    @Transactional
    public PublishResponse publishDraft(Long draftId, PublishRequest request) throws IOException {
        TemplateDraft draft = draftRepository.findById(draftId)
                .orElseThrow(() -> new RuntimeException("Draft not found"));

        TemplateVersion baseVersion = draft.getBaseVersion();
        if (baseVersion == null || !hasBasePackageSource(baseVersion)) {
            throw new RuntimeException("Base version requires package_object_key (OSS) or package_url for publish");
        }

        byte[] baseZipBytes = downloadBaseVersionZip(baseVersion);

        // 调用 ExportService，根据 editor_state_json 生成新的 ZIP（与 preview 逻辑相同）
        String editorType = draft.getTemplate().getDesignerType();
        String templateCode = draft.getTemplate().getCode();
        String versionSemver = request.getVersionSemver();

        byte[] outZipBytes = exportService.exportZip(
                editorType,
                templateCode,
                versionSemver,
                baseZipBytes,
                draft.getEditorStateJson()
        );
        outZipBytes = maybeInjectPreviewImage(outZipBytes, draft);
        validatePublishedZip(outZipBytes, templateCode, versionSemver);
        String sha256 = calculateSHA256(new ByteArrayInputStream(outZipBytes));
        String packageObjectKey = buildTemplatePackageObjectKey(templateCode, versionSemver);

        try {
            objectStorageService.putObject(packageObjectKey, outZipBytes, "application/zip");
        } catch (ObjectStorageException e) {
            throw new RuntimeException("failed to upload publish zip to object storage: " + e.getMessage(), e);
        }

        String zipUrl = null;
        try {
            int minutes = Math.max(1, designerPackageUrlSignExpireMinutes);
            zipUrl = objectStorageService.signGetUrl(packageObjectKey, Duration.ofMinutes(minutes));
        } catch (Exception e) {
            log.warn("[designer-publish] could not sign package_url (objectKey={}): {}", packageObjectKey, e.getMessage());
        }

        // 创建 build 记录
        TemplateBuild build = new TemplateBuild();
        build.setDraft(draft);
        build.setVersionSemver(versionSemver);
        build.setOutputZipUrl(zipUrl);
        build.setChecksumSha256(sha256);
        build.setBuildLogJson("{}"); // 可以后续扩展
        build.setStatus("SUCCESS");
        build = buildRepository.save(build);

        // 创建 template version（默认为 INACTIVE）
        TemplateVersion version = new TemplateVersion();
        version.setTemplate(draft.getTemplate());
        version.setVersion(versionSemver);
        version.setPackageObjectKey(packageObjectKey);
        version.setPackageUrl(zipUrl);
        version.setChecksum(sha256);
        JsonNode publishedManifest = DesignerManifestSupport.readManifestJsonFromZip(outZipBytes, objectMapper);
        if (publishedManifest != null) {
            version.setManifestJson(objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(publishedManifest));
        } else {
            version.setManifestJson(generateManifestJsonForVersion(draft, versionSemver, baseZipBytes));
        }
        version.setStatus("INACTIVE");
        version = versionRepository.save(version);

        // 如果需要激活
        if (request.isActivate()) {
            adminService.activateTemplateVersion(draft.getTemplate().getId(), version.getId());
        }

        // 更新草稿状态
        draft.setStatus("PUBLISHED");
        draftRepository.save(draft);
        backfillTemplateCoverUrlFromDraft(draft);

        return new PublishResponse(build.getId(), version.getId(), zipUrl, sha256);
    }

    /**
     * 发布后将草稿里维护的全局预览图回写到 template.coverUrl，供模板列表直接展示。
     * 解析失败只记录告警，不中断发布主流程。
     */
    private void backfillTemplateCoverUrlFromDraft(TemplateDraft draft) {
        String previewImage = extractPreviewImageFromEditorStateJson(draft.getEditorStateJson());
        if (previewImage == null) {
            return;
        }
        Template template = draft.getTemplate();
        if (template == null) {
            return;
        }
        if (!previewImage.equals(template.getCoverUrl())) {
            template.setCoverUrl(previewImage);
            templateRepository.save(template);
        }
    }

    /**
     * 发布前尽量用草稿全局预览图覆盖 ZIP 根目录 preview.jpg。
     * 失败仅告警，不阻断发布主流程。
     */
    private byte[] maybeInjectPreviewImage(byte[] zipBytes, TemplateDraft draft) {
        String previewRef = extractPreviewImageFromEditorStateJson(draft.getEditorStateJson());
        if (previewRef == null) {
            return zipBytes;
        }
        byte[] previewBytes = resolvePreviewImageBytes(previewRef);
        if (previewBytes == null || previewBytes.length == 0) {
            return zipBytes;
        }
        try {
            return replacePreviewInZip(zipBytes, previewBytes);
        } catch (Exception e) {
            log.warn("[designer-publish] replace preview.jpg in zip failed: {}", e.getMessage());
            return zipBytes;
        }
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

    private String saveFile(MultipartFile file, Long draftId) throws IOException {
        Path storageDir = Paths.get(storageBasePath, "assets", draftId.toString());
        Files.createDirectories(storageDir);

        String originalFilename = file.getOriginalFilename();
        String safeName;
        if (originalFilename == null || originalFilename.isBlank()) {
            safeName = "asset.bin";
        } else {
            String normalized = originalFilename.replace("\\", "/");
            safeName = Paths.get(normalized).getFileName().toString();
            if (safeName.isBlank()) {
                safeName = "asset.bin";
            }
        }
        String filename = UUID.randomUUID().toString() + "_" + safeName;
        Path filePath = storageDir.resolve(filename);
        file.transferTo(filePath.toFile());
        // ./storage/designer resolves against JVM user.dir (Run Configuration working dir), not the git repo path.
        log.info(
                "Designer asset saved draftId={} file={} (base-path absolute: {})",
                draftId,
                filePath.toAbsolutePath(),
                Paths.get(storageBasePath).toAbsolutePath()
        );

        return "/storage/designer/assets/" + draftId + "/" + filename;
    }

    // 仍用于发布流程；预览流程已改为使用 TemplateDesignerExportService
    private String exportDraftToZip(TemplateDraft draft, String versionSemver) throws IOException {
        Path tempDir = Files.createTempDirectory("draft_export_" + draft.getId());
        
        try {
            // 基于 editor_state_json 生成 manifest.json / rules.json / flow.json
            generateRuntimeFilesForDraft(draft, tempDir, versionSemver);

            // 复制资产文件
            List<TemplateDraftAsset> assets = assetRepository.findByDraftId(draft.getId());
            for (TemplateDraftAsset asset : assets) {
                Path assetPath = Paths.get(storageBasePath, asset.getStorageUrl().replaceFirst("/storage/designer/", ""));
                if (Files.exists(assetPath)) {
                    String assetFilename = assetPath.getFileName().toString();
                    // 将所有资源放到 assets/styles 下，方便 STYLE_PORTRAIT_V1 使用
                    Path targetPath = tempDir.resolve("assets").resolve("styles").resolve(assetFilename);
                    Files.createDirectories(targetPath.getParent());
                    Files.copy(assetPath, targetPath);
                }
            }

            // 创建 zip
            String zipFilename = "template_" + draft.getTemplate().getCode() + "_" + draft.getId() + ".zip";
            Path zipPath = Paths.get(storageBasePath, "builds", zipFilename);
            Files.createDirectories(zipPath.getParent());

            try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(zipPath.toFile()))) {
                addDirectoryToZip(tempDir.toFile(), tempDir.toFile(), zos);
            }

            return zipPath.toString();
        } finally {
            // 清理临时目录
            deleteDirectory(tempDir.toFile());
        }
    }

    private void addDirectoryToZip(File sourceDir, File baseDir, ZipOutputStream zos) throws IOException {
        File[] files = sourceDir.listFiles();
        if (files == null) return;

        for (File file : files) {
            if (file.isDirectory()) {
                addDirectoryToZip(file, baseDir, zos);
            } else {
                String relativePath = baseDir.toPath().relativize(file.toPath()).toString().replace("\\", "/");
                ZipEntry entry = new ZipEntry(relativePath);
                zos.putNextEntry(entry);
                Files.copy(file.toPath(), zos);
                zos.closeEntry();
            }
        }
    }

    private void deleteDirectory(File directory) {
        if (directory.exists()) {
            File[] files = directory.listFiles();
            if (files != null) {
                for (File file : files) {
                    if (file.isDirectory()) {
                        deleteDirectory(file);
                    } else {
                        file.delete();
                    }
                }
            }
            directory.delete();
        }
    }

    private String calculateSHA256(InputStream inputStream) throws IOException {
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (Exception e) {
            throw new RuntimeException("Failed to get SHA-256 instance", e);
        }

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
    }

    private void validatePublishedZip(byte[] zipBytes, String expectedTemplateCode, String expectedVersion) throws IOException {
        Set<String> names = new HashSet<>();
        String manifestText = null;
        String rulesText = null;
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(zipBytes))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                names.add(entry.getName());
                if ("manifest.json".equals(entry.getName())) {
                    manifestText = new String(zis.readAllBytes());
                } else if ("rules.json".equals(entry.getName())) {
                    rulesText = new String(zis.readAllBytes());
                }
            }
        }

        requireZipEntry(names, "manifest.json");
        requireZipEntry(names, "rules.json");
        requireZipEntry(names, "flow.json");
        requireZipEntry(names, "ai.json");
        boolean hasAssets = names.stream().anyMatch(n -> n.startsWith("assets/"));
        if (!hasAssets) {
            throw new RuntimeException("invalid package: assets/ directory content not found");
        }

        if (manifestText == null || manifestText.isBlank()) {
            throw new RuntimeException("invalid package: manifest.json is empty");
        }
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
        validateRulesSchema(rulesText);
    }

    private void requireZipEntry(Set<String> names, String required) {
        if (!names.contains(required)) {
            throw new RuntimeException("invalid package: missing " + required);
        }
    }

    private String textOrNull(JsonNode node, String field) {
        if (node == null || node.get(field) == null || node.get(field).isNull()) {
            return null;
        }
        return node.get(field).asText();
    }

    private String extractPreviewImageFromEditorStateJson(String editorStateJson) {
        if (editorStateJson == null || editorStateJson.isBlank()) {
            return null;
        }
        try {
            JsonNode root = objectMapper.readTree(editorStateJson);
            JsonNode value = root.path("formState").path("meta").path("previewImage");
            if (value.isMissingNode() || value.isNull()) {
                return null;
            }
            String preview = value.asText(null);
            if (preview == null) {
                return null;
            }
            String trimmed = preview.trim();
            return trimmed.isEmpty() ? null : trimmed;
        } catch (Exception e) {
            log.warn("[designer-publish] parse previewImage from editor_state_json failed: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 支持 /storage/designer/...（本地）与 http(s) URL。
     * 读取失败返回 null 并记录 warn，不阻断发布。
     */
    private byte[] resolvePreviewImageBytes(String previewRef) {
        String ref = previewRef == null ? null : previewRef.trim();
        if (ref == null || ref.isEmpty()) {
            return null;
        }
        try {
            String lower = ref.toLowerCase();
            if (lower.startsWith("http://") || lower.startsWith("https://")) {
                ResponseEntity<byte[]> resp = restTemplate.getForEntity(URI.create(ref), byte[].class);
                if (!resp.getStatusCode().is2xxSuccessful() || resp.getBody() == null || resp.getBody().length == 0) {
                    log.warn("[designer-publish] previewImage http download failed: status={}", resp.getStatusCode());
                    return null;
                }
                return resp.getBody();
            }
            Path path;
            if (ref.startsWith("/storage/designer/")) {
                String rel = ref.substring("/storage/designer/".length());
                path = Paths.get(storageBasePath, rel).normalize();
            } else {
                path = Paths.get(ref).normalize();
            }
            if (!Files.exists(path) || !Files.isRegularFile(path)) {
                log.warn("[designer-publish] previewImage file not found: {}", path);
                return null;
            }
            return Files.readAllBytes(path);
        } catch (Exception e) {
            log.warn("[designer-publish] resolve previewImage bytes failed: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 覆盖 ZIP 根目录 preview.jpg；若已有 preview.jpg / preview.png，先移除旧条目。
     */
    private byte[] replacePreviewInZip(byte[] zipBytes, byte[] previewBytes) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream(zipBytes.length + previewBytes.length + 1024);
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(zipBytes));
             ZipOutputStream zos = new ZipOutputStream(baos)) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                String name = entry.getName();
                if ("preview.jpg".equalsIgnoreCase(name) || "preview.png".equalsIgnoreCase(name)) {
                    continue;
                }
                ZipEntry out = new ZipEntry(name);
                zos.putNextEntry(out);
                zos.write(zis.readAllBytes());
                zos.closeEntry();
            }
            ZipEntry previewEntry = new ZipEntry("preview.jpg");
            zos.putNextEntry(previewEntry);
            zos.write(previewBytes);
            zos.closeEntry();
        }
        return baos.toByteArray();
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

    /**
     * 基于 draft.editor_state_json 生成运行时文件：manifest.json / rules.json / flow.json
     * <p>通过 {@link TemplateTypeRegistry} 分发至各 {@link com.mg.platform.service.designer.type.TemplateTypeStrategy}。</p>
     */
    private void generateRuntimeFilesForDraft(TemplateDraft draft, Path tempDir, String versionSemver) throws IOException {
        TemplateTypeRuntimeContext ctx = TemplateTypeRuntimeContext.builder()
                .draft(draft)
                .tempDir(tempDir)
                .versionSemver(versionSemver)
                .objectMapper(objectMapper)
                .build();
        String registryKey = templateTypeRoutingService.resolveRegistryKey(draft.getTemplate().getDesignerType());
        templateTypeRegistry.resolve(registryKey).generateRuntimeFiles(ctx);
    }

    private String generateManifestJsonForVersion(TemplateDraft draft, String versionSemver, byte[] baseZipBytes) {
        try {
            JsonNode baseline = DesignerManifestSupport.readManifestJsonFromZip(baseZipBytes, objectMapper);
            ObjectNode manifest =
                    DesignerManifestSupport.buildRuntimeManifestNode(draft, versionSemver, objectMapper, baseline);
            return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(manifest);
        } catch (Exception e) {
            throw new RuntimeException("Failed to generate manifestJson for version: " + e.getMessage(), e);
        }
    }

    private String uploadZipToStorage(String zipPath, String templateCode, String version) {
        // 简化实现，实际应该上传到对象存储（S3等）
        // 返回可访问的 URL
        return "/storage/designer/builds/" + Paths.get(zipPath).getFileName().toString();
    }

    private Path saveZipBytesToStorage(byte[] zipBytes, String templateCode, String versionSemver) throws IOException {
        Path dir = Paths.get(storageBasePath, "builds");
        Files.createDirectories(dir);
        String fileName = "tpl_" + templateCode + "_" + versionSemver + ".zip";
        Path path = dir.resolve(fileName);
        Files.write(path, zipBytes);
        return path;
    }

    /**
     * 供 image-pipeline 拉取预览 ZIP：优先 OSS 临时对象 + 短有效期预签名 URL（不写库）。
     * {@code object-storage.type=none} 时回退本地 builds 路径，便于开发。
     */
    private String resolvePreviewPipelineDownloadUrl(
            byte[] outZipBytes, String templateCode, String versionSemver, Long draftId) throws IOException {
        String objectKey = buildDesignerPreviewObjectKey(draftId);
        try {
            objectStorageService.putObject(objectKey, outZipBytes, "application/zip");
            int minutes = Math.max(1, designerPreviewSignExpireMinutes);
            return objectStorageService.signGetUrl(objectKey, Duration.ofMinutes(minutes));
        } catch (ObjectStorageException e) {
            log.warn(
                    "[designer-preview] object storage unavailable, fallback local downloadUrl for pipeline: {}",
                    e.getMessage());
            Path zipPath = saveZipBytesToStorage(outZipBytes, templateCode, versionSemver);
            return uploadZipToStorage(zipPath.toString(), templateCode, versionSemver);
        }
    }

    private String buildDesignerPreviewObjectKey(Long draftId) {
        String prefix =
                (designerPreviewKeyPrefix == null || designerPreviewKeyPrefix.isBlank())
                        ? "designer/previews"
                        : designerPreviewKeyPrefix.trim();
        while (prefix.startsWith("/")) {
            prefix = prefix.substring(1);
        }
        while (prefix.endsWith("/")) {
            prefix = prefix.substring(0, prefix.length() - 1);
        }
        return prefix + "/draft_" + draftId + "/" + UUID.randomUUID() + ".zip";
    }

    private boolean hasBasePackageSource(TemplateVersion baseVersion) {
        if (resolveOssObjectKeyForBasePackage(baseVersion.getPackageObjectKey()) != null) {
            return true;
        }
        String u = baseVersion.getPackageUrl();
        return u != null && !u.isBlank();
    }

    /**
     * 基线包：优先 {@code package_object_key} → OSS SDK；否则 {@code package_url}（HTTP 或本地路径，与历史行为一致）。
     */
    private byte[] downloadBaseVersionZip(TemplateVersion baseVersion) throws IOException {
        String ossKey = resolveOssObjectKeyForBasePackage(baseVersion.getPackageObjectKey());
        if (ossKey != null) {
            try {
                return objectStorageService.getObject(ossKey);
            } catch (ObjectStorageException e) {
                throw new IOException("Failed to load base zip from OSS (package_object_key): " + e.getMessage(), e);
            }
        }
        String packageUrl = baseVersion.getPackageUrl();
        if (packageUrl == null || packageUrl.isBlank()) {
            throw new IllegalArgumentException("package_url must not be null or empty when package_object_key is absent");
        }
        return downloadBaseZip(packageUrl);
    }

    /** 与 AdminService 创建版本校验相同的 key 解析（占位、http(s) 取 path 等）。 */
    private static String resolveOssObjectKeyForBasePackage(String raw) {
        if (raw == null) {
            return null;
        }
        String t = raw.trim();
        if (t.isEmpty() || isPlaceholderPackageObjectKey(t)) {
            return null;
        }
        if (t.startsWith("http://") || t.startsWith("https://")) {
            String path = extractPathFromHttpUrl(t);
            return (path == null || path.isBlank()) ? null : path;
        }
        return t;
    }

    private static boolean isPlaceholderPackageObjectKey(String trimmedNonEmpty) {
        return "PENDING".equalsIgnoreCase(trimmedNonEmpty) || "__PENDING__".equalsIgnoreCase(trimmedNonEmpty);
    }

    private static String extractPathFromHttpUrl(String url) {
        try {
            URI uri = URI.create(url);
            String path = uri.getPath();
            if (path == null || path.isBlank()) {
                return null;
            }
            if (path.startsWith("/")) {
                path = path.substring(1);
            }
            return path.isEmpty() ? null : path;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private byte[] downloadBaseZip(String packageUrl) throws IOException {
        if (packageUrl == null || packageUrl.isEmpty()) {
            throw new IllegalArgumentException("packageUrl must not be null or empty");
        }

        String lower = packageUrl.toLowerCase();
        if (lower.startsWith("http://") || lower.startsWith("https://")) {
            // 下载远程 ZIP
            try {
                ResponseEntity<byte[]> resp = restTemplate.getForEntity(URI.create(packageUrl), byte[].class);
                if (!resp.getStatusCode().is2xxSuccessful() || resp.getBody() == null) {
                    throw new IOException("Failed to download base zip, status=" + resp.getStatusCode());
                }
                return resp.getBody();
            } catch (Exception e) {
                throw new IOException("Failed to download base zip from url: " + packageUrl + " - " + e.getMessage(), e);
            }
        }

        // 处理本地或类路径映射，例如 /packages/xxx.zip → src/main/resources/static/packages/xxx.zip
        Path path;
        if (packageUrl.startsWith("/packages/")) {
            String rel = packageUrl.substring("/packages/".length()); // xxx.zip
            // 开发环境下，静态资源通常在 src/main/resources/static/packages/
            path = Paths.get("src", "main", "resources", "static", "packages", rel);
            if (!Files.exists(path)) {
                // 退回到当前工作目录下的 static/packages
                path = Paths.get("static", "packages", rel);
            }
        } else {
            String cleaned = packageUrl.startsWith("/") ? packageUrl.substring(1) : packageUrl;
            path = Paths.get(cleaned);
        }

        if (!Files.exists(path)) {
            throw new IOException("Base zip file not found for packageUrl=" + packageUrl + ", resolvedPath=" + path);
        }

        return Files.readAllBytes(path);
    }

    /**
     * @param downloadUrl 可 HTTP GET 的 ZIP 地址（预览场景推荐短 TTL 预签名 URL，不落库）
     */
    private String callPipelinePreview(TemplateDraft draft, String downloadUrl, String sha256) {
        try {
            // 准备请求体
            Map<String, Object> requestBody = new HashMap<>();
            requestBody.put("templateCode", draft.getTemplate().getCode());
            requestBody.put("versionSemver", "preview_" + draft.getId());
            requestBody.put("downloadUrl", downloadUrl);
            requestBody.put("checksumSha256", sha256);
            // 需要一个测试图片路径，这里简化处理
            requestBody.put("rawPath", getDefaultTestImagePath());

            // 调用 image-pipeline
            String pipelineUrl = pipelineBaseUrl + "/pipeline/v2/process";
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<Map<String, Object>> request = new HttpEntity<>(requestBody, headers);

            ResponseEntity<Map> response = restTemplate.postForEntity(pipelineUrl, request, Map.class);

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                Map<String, Object> responseBody = response.getBody();
                Boolean ok = (Boolean) responseBody.get("ok");
                if (ok != null && ok) {
                    Map<String, Object> outputs = (Map<String, Object>) responseBody.get("outputs");
                    if (outputs != null) {
                        String previewUrl = (String) outputs.get("previewUrl");
                        if (previewUrl != null) {
                            // 如果是相对路径，转换为完整 URL
                            if (previewUrl.startsWith("/")) {
                                return pipelineBaseUrl + previewUrl;
                            }
                            return previewUrl;
                        }
                    }
                }
            }

            throw new RuntimeException("Pipeline preview failed: " + response.getBody());
        } catch (Exception e) {
            throw new RuntimeException("Failed to call pipeline preview: " + e.getMessage(), e);
        }
    }

    private String getDefaultTestImagePath() {
        // 返回一个默认的测试图片路径
        // 实际应该从配置或请求中获取
        return "./storage/test/test_image.jpg";
    }

    @Data
    public static class CreateDraftRequest {
        private Long templateId;
        private Long baseVersionId;
        private String editorType;
        private String schemaVersion;
        private String editorStateJson;
        /** 若设置：从该 DRAFT 的资产目录复制到新草稿，并重写 editorStateJson 中的 /storage/designer/assets/{id}/ 路径 */
        private Long copyAssetsFromDraftId;
    }

    @Data
    public static class UpdateDraftRequest {
        private String editorStateJson;
        private String status;
    }

    @Data
    public static class PreviewResponse {
        private String previewUrl;

        public PreviewResponse(String previewUrl) {
            this.previewUrl = previewUrl;
        }
    }

    @Data
    public static class PublishRequest {
        private String versionSemver;
        private boolean activate = false;
    }

    @Data
    public static class PublishResponse {
        private Long buildId;
        private Long versionId;
        private String zipUrl;
        private String checksumSha256;

        public PublishResponse(Long buildId, Long versionId, String zipUrl, String checksumSha256) {
            this.buildId = buildId;
            this.versionId = versionId;
            this.zipUrl = zipUrl;
            this.checksumSha256 = checksumSha256;
        }
    }
}
