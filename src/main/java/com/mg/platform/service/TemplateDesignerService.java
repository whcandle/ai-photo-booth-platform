package com.mg.platform.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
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
import com.mg.platform.repo.TemplateVersionRepository;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.io.*;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@Service
@RequiredArgsConstructor
public class TemplateDesignerService {
    private final TemplateDraftRepository draftRepository;
    private final TemplateDraftAssetRepository assetRepository;
    private final TemplateBuildRepository buildRepository;
    private final TemplateRepository templateRepository;
    private final TemplateVersionRepository versionRepository;
    private final AdminService adminService;
    private final RestTemplate restTemplate;
    private final TemplateDesignerExportService exportService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${designer.storage.base-path:./storage/designer}")
    private String storageBasePath;

    @Value("${designer.pipeline.url:http://localhost:9002}")
    private String pipelineBaseUrl;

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

        TemplateDraft draft = new TemplateDraft();
        draft.setTemplate(template);
        draft.setBaseVersion(baseVersion);
        draft.setEditorType(request.getEditorType());
        draft.setSchemaVersion(request.getSchemaVersion());
        draft.setEditorStateJson(request.getEditorStateJson());
        draft.setStatus("DRAFT");

        return draftRepository.save(draft);
    }

    public TemplateDraft getDraft(Long id) {
        return draftRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Draft not found"));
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
        if (baseVersion == null || baseVersion.getPackageUrl() == null) {
            throw new RuntimeException("Base version with packageUrl is required for preview");
        }

        // 下载 base ZIP
        byte[] baseZipBytes = downloadBaseZip(baseVersion.getPackageUrl());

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

        // 写入本地存储，生成 packageUrl
        Path zipPath = saveZipBytesToStorage(outZipBytes, templateCode, versionSemver);
        String tempZipUrl = uploadZipToStorage(zipPath.toString(), templateCode, versionSemver);

        // 计算 SHA256
        String sha256 = calculateSHA256(new ByteArrayInputStream(outZipBytes));

        // 调用 image-pipeline 预览
        String previewUrl = callPipelinePreview(draft, tempZipUrl, sha256);

        return new PreviewResponse(previewUrl);
    }

    @Transactional
    public PublishResponse publishDraft(Long draftId, PublishRequest request) throws IOException {
        TemplateDraft draft = draftRepository.findById(draftId)
                .orElseThrow(() -> new RuntimeException("Draft not found"));

        TemplateVersion baseVersion = draft.getBaseVersion();
        if (baseVersion == null || baseVersion.getPackageUrl() == null) {
            throw new RuntimeException("Base version with packageUrl is required for publish");
        }

        // 下载 base ZIP
        byte[] baseZipBytes = downloadBaseZip(baseVersion.getPackageUrl());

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

        // 写入本地存储，生成 packageUrl
        Path zipPath = saveZipBytesToStorage(outZipBytes, templateCode, versionSemver);
        String zipUrl = uploadZipToStorage(zipPath.toString(), templateCode, versionSemver);

        // 计算 SHA256
        String sha256 = calculateSHA256(new ByteArrayInputStream(outZipBytes));

        // 创建 build 记录
        TemplateBuild build = new TemplateBuild();
        build.setDraft(draft);
        build.setVersionSemver(request.getVersionSemver());
        build.setOutputZipUrl(zipUrl);
        build.setChecksumSha256(sha256);
        build.setBuildLogJson("{}"); // 可以后续扩展
        build.setStatus("SUCCESS");
        build = buildRepository.save(build);

        // 创建 template version（默认为 INACTIVE）
        TemplateVersion version = new TemplateVersion();
        version.setTemplate(draft.getTemplate());
        version.setVersion(request.getVersionSemver());
        version.setPackageUrl(zipUrl);
        version.setChecksum(sha256);
        version.setManifestJson(generateManifestJsonForVersion(draft, request.getVersionSemver()));
        version.setStatus("INACTIVE");
        version = versionRepository.save(version);

        // 如果需要激活
        if (request.isActivate()) {
            adminService.activateTemplateVersion(draft.getTemplate().getId(), version.getId());
        }

        // 更新草稿状态
        draft.setStatus("PUBLISHED");
        draftRepository.save(draft);

        return new PublishResponse(build.getId(), version.getId(), zipUrl, sha256);
    }

    private String saveFile(MultipartFile file, Long draftId) throws IOException {
        Path storageDir = Paths.get(storageBasePath, "assets", draftId.toString());
        Files.createDirectories(storageDir);

        String filename = UUID.randomUUID().toString() + "_" + file.getOriginalFilename();
        Path filePath = storageDir.resolve(filename);
        file.transferTo(filePath.toFile());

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

    /**
     * 基于 draft.editor_state_json 生成运行时文件：manifest.json / rules.json / flow.json
     */
    private void generateRuntimeFilesForDraft(TemplateDraft draft, Path tempDir, String versionSemver) throws IOException {
        ObjectNode manifest = buildManifestNode(draft, versionSemver);

        // assets 配置：规则和 flow 均放在 assets 路径下
        ObjectNode assetsNode = manifest.putObject("assets");
        assetsNode.put("basePath", "assets");
        assetsNode.put("rules", "rules.json");
        assetsNode.put("flow", "flow.json");

        ObjectNode rules = objectMapper.createObjectNode();
        ObjectNode flow = objectMapper.createObjectNode();
        flow.put("version", 1);
        flow.putArray("steps");

        String designerType = draft.getTemplate().getDesignerType();

        // 从 editor_state_json 提取 formState（如果存在）
        JsonNode formStateNode = null;
        if (draft.getEditorStateJson() != null) {
            try {
                JsonNode root = objectMapper.readTree(draft.getEditorStateJson());
                formStateNode = root.get("formState");
            } catch (Exception ignored) {
            }
        }

        if ("ID_PHOTO_V1".equals(designerType)) {
            // pipelineMode + segmentation 规则
            rules.put("pipelineMode", "C_CUTOUT_COMPOSE");
            ObjectNode segNode = rules.putObject("segmentation");
            if (formStateNode != null && formStateNode.has("segmentation")) {
                JsonNode seg = formStateNode.get("segmentation");
                segNode.put("enabled", seg.has("enabled") && seg.get("enabled").asBoolean(true));
                if (seg.has("prefer") && seg.get("prefer").isArray()) {
                    ArrayNode preferNode = segNode.putArray("prefer");
                    seg.get("prefer").forEach(p -> preferNode.add(p.asText()));
                } else {
                    ArrayNode preferNode = segNode.putArray("prefer");
                    preferNode.add("removebg");
                    preferNode.add("rembg");
                }
                segNode.put("timeoutMs", seg.has("timeoutMs") ? seg.get("timeoutMs").asInt(6000) : 6000);
                segNode.put("featherPx", seg.has("featherPx") ? seg.get("featherPx").asInt(2) : 2);
            } else {
                segNode.put("enabled", true);
                ArrayNode preferNode = segNode.putArray("prefer");
                preferNode.add("removebg");
                preferNode.add("rembg");
                segNode.put("timeoutMs", 6000);
                segNode.put("featherPx", 2);
            }
        } else if ("STYLE_PORTRAIT_V1".equals(designerType)) {
            // B_IMG2IMG 模式 + ai.variants
            rules.put("pipelineMode", "B_IMG2IMG");
            ObjectNode aiNode = rules.putObject("ai");
            aiNode.put("timeoutMs", 30000);
            ArrayNode variantsNode = aiNode.putArray("variants");

            if (formStateNode != null && formStateNode.has("ai") && formStateNode.get("ai").has("variants")) {
                JsonNode variants = formStateNode.get("ai").get("variants");
                if (variants.isArray()) {
                    for (JsonNode v : variants) {
                        ObjectNode vNode = variantsNode.addObject();
                        vNode.put("name", v.has("name") ? v.get("name").asText() : "");
                        vNode.put("prompt", v.has("prompt") ? v.get("prompt").asText() : "");

                        // styleImages: 目前仅使用单个 styleImage 字段
                        ArrayNode styleImagesNode = vNode.putArray("styleImages");
                        if (v.has("styleImage")) {
                            styleImagesNode.add(v.get("styleImage").asText());
                        }

                        ObjectNode paramsNode = vNode.putObject("parameters");
                        JsonNode params = v.get("parameters");
                        if (params != null && params.isObject()) {
                            paramsNode.put("size", params.has("size") ? params.get("size").asText() : "1024x1024");
                            paramsNode.put("watermark", params.has("watermark") ? params.get("watermark").asText() : "none");
                            paramsNode.put("enable_interleave", params.has("enable_interleave") && params.get("enable_interleave").asBoolean(false));
                            paramsNode.put("n", params.has("n") ? params.get("n").asInt(1) : 1);
                        } else {
                            paramsNode.put("size", "1024x1024");
                            paramsNode.put("watermark", "none");
                            paramsNode.put("enable_interleave", false);
                            paramsNode.put("n", 1);
                        }
                    }
                }
            }
        }

        // 写入文件
        Files.createDirectories(tempDir);
        Files.writeString(tempDir.resolve("manifest.json"), objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(manifest));
        Files.writeString(tempDir.resolve("rules.json"), objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(rules));
        Files.writeString(tempDir.resolve("flow.json"), objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(flow));
    }

    private ObjectNode buildManifestNode(TemplateDraft draft, String versionSemver) {
        ObjectNode manifest = objectMapper.createObjectNode();
        manifest.put("manifestVersion", 1);
        manifest.put("templateCode", draft.getTemplate().getCode());
        manifest.put("versionSemver", versionSemver);

        // 默认 output
        ObjectNode outputNode = manifest.putObject("output");
        outputNode.put("width", 1024);
        outputNode.put("height", 1024);
        outputNode.put("format", "png");

        // 默认 compose 结构
        ObjectNode composeNode = manifest.putObject("compose");
        composeNode.put("background", "bg.png");
        composeNode.putArray("photos");
        composeNode.putArray("stickers");

        return manifest;
    }

    private String generateManifestJsonForVersion(TemplateDraft draft, String versionSemver) {
        try {
            ObjectNode manifest = buildManifestNode(draft, versionSemver);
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

    private String callPipelinePreview(TemplateDraft draft, String zipUrl, String sha256) {
        try {
            // 准备请求体
            Map<String, Object> requestBody = new HashMap<>();
            requestBody.put("templateCode", draft.getTemplate().getCode());
            requestBody.put("versionSemver", "preview_" + draft.getId());
            requestBody.put("downloadUrl", zipUrl);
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
