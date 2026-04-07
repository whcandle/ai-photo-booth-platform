package com.mg.platform.service.designer.type;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.mg.platform.domain.TemplateDraft;

import java.io.ByteArrayInputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Manifest JSON 构建：分别从原 {@code TemplateDesignerService.buildManifestNode} 与
 * {@code TemplateDesignerExportService.buildBaseManifest} 抽取，供策略复用。
 */
public final class DesignerManifestSupport {

    private DesignerManifestSupport() {}

    /**
     * 从模板 ZIP 根目录读取 {@code manifest.json}；失败时返回 {@code null}。
     */
    public static JsonNode readManifestJsonFromZip(byte[] zipBytes, ObjectMapper objectMapper) {
        if (zipBytes == null || zipBytes.length == 0 || objectMapper == null) {
            return null;
        }
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(zipBytes))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                if ("manifest.json".equals(entry.getName())) {
                    byte[] content = zis.readAllBytes();
                    if (content.length == 0) {
                        return null;
                    }
                    return objectMapper.readTree(content);
                }
            }
        } catch (Exception ignored) {
            return null;
        }
        return null;
    }

    /** 与 image-pipeline ManifestLoader 对齐：至少一条 photo，避免 Preview 空 {@code compose.photos} 校验失败。 */
    public static ObjectNode buildRuntimeManifestNode(TemplateDraft draft, String versionSemver, ObjectMapper objectMapper) {
        return buildRuntimeManifestNode(draft, versionSemver, objectMapper, null);
    }

    public static ObjectNode buildRuntimeManifestNode(
            TemplateDraft draft, String versionSemver, ObjectMapper objectMapper, JsonNode baselineManifest) {
        ObjectNode manifest = objectMapper.createObjectNode();
        manifest.put("manifestVersion", 1);
        manifest.put("templateCode", draft.getTemplate().getCode());
        manifest.put("versionSemver", versionSemver);

        ObjectNode outputNode = manifest.putObject("output");
        outputNode.put("width", 1024);
        outputNode.put("height", 1024);
        outputNode.put("format", "png");

        ObjectNode composeNode = manifest.putObject("compose");
        composeNode.put("background", "bg.png");
        composeNode.putArray("photos");
        composeNode.putArray("stickers");

        applyComposePhotos(manifest, baselineManifest, objectMapper);
        return manifest;
    }

    public static ObjectNode buildExportManifestNode(String templateCode, String versionSemver, ObjectMapper objectMapper) {
        return buildExportManifestNode(templateCode, versionSemver, objectMapper, null);
    }

    public static ObjectNode buildExportManifestNode(
            String templateCode, String versionSemver, ObjectMapper objectMapper, JsonNode baselineManifest) {
        ObjectNode manifest = objectMapper.createObjectNode();
        manifest.put("manifestVersion", 1);
        manifest.put("templateCode", templateCode);
        manifest.put("versionSemver", versionSemver);

        ObjectNode assetsNode = manifest.putObject("assets");
        assetsNode.put("basePath", "assets");
        assetsNode.put("rules", "rules.json");
        assetsNode.put("flow", "flow.json");

        ObjectNode outputNode = manifest.putObject("output");
        outputNode.put("width", 1024);
        outputNode.put("height", 1024);
        outputNode.put("format", "png");

        ObjectNode composeNode = manifest.putObject("compose");
        composeNode.put("background", "bg.png");
        composeNode.putArray("photos");
        composeNode.putArray("stickers");

        applyComposePhotos(manifest, baselineManifest, objectMapper);
        return manifest;
    }

    /**
     * 若基线 manifest 含非空 {@code compose.photos}，则合并到当前 manifest；否则若 photos 为空则写入一条默认 raw slot。
     */
    static void applyComposePhotos(ObjectNode manifest, JsonNode baselineManifest, ObjectMapper objectMapper) {
        JsonNode composeNode = manifest.get("compose");
        if (!(composeNode instanceof ObjectNode)) {
            return;
        }
        ObjectNode compose = (ObjectNode) composeNode;

        JsonNode baselinePhotos = null;
        if (baselineManifest != null && baselineManifest.has("compose")) {
            JsonNode bc = baselineManifest.get("compose");
            if (bc != null && bc.has("photos") && bc.get("photos").isArray() && bc.get("photos").size() > 0) {
                baselinePhotos = bc.get("photos");
            }
        }

        if (baselinePhotos != null) {
            compose.set("photos", baselinePhotos.deepCopy());
            return;
        }

        JsonNode existing = compose.get("photos");
        if (existing != null && existing.isArray() && existing.size() > 0) {
            return;
        }

        ArrayNode photos = compose.putArray("photos");
        ObjectNode slot = objectMapper.createObjectNode();
        slot.put("id", "p1");
        slot.put("source", "raw");
        slot.put("x", 0);
        slot.put("y", 0);
        slot.put("w", 960);
        slot.put("h", 1280);
        slot.put("fit", "cover");
        slot.put("z", 0);
        photos.add(slot);
    }
}
