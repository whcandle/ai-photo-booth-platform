package com.mg.platform.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.mg.platform.common.util.ZipUtil;

/**
 * Export designer-edited templates into final ZIP packages based on editorType.
 *
 * <p>This service operates on a base ZIP (e.g. upstream template package) and applies
 * overrides generated from the designer state (manifest/rules + assets).</p>
 *
 * <p>Supported editor types:</p>
 * <ul>
 *   <li>ID_PHOTO_V1</li>
 *   <li>STYLE_PORTRAIT_V1</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class TemplateDesignerExportService {

    private final DraftAssetsResolver draftAssetsResolver;
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * Export a new ZIP based on baseZipBytes and designer state.
     *
     * @param editorType      designer type, e.g. ID_PHOTO_V1 / STYLE_PORTRAIT_V1
     * @param templateCode    template code
     * @param versionSemver   version string
     * @param baseZipBytes    original template zip bytes
     * @param editorStateJson draft.editor_state_json (contains fabricJson + formState + schemaVersion)
     */
    public byte[] exportZip(
            String editorType,
            String templateCode,
            String versionSemver,
            byte[] baseZipBytes,
            String editorStateJson
    ) throws IOException {
        if (editorType == null) {
            throw new IllegalArgumentException("editorType must not be null");
        }

        JsonNode formStateNode = null;
        if (editorStateJson != null && !editorStateJson.isEmpty()) {
            try {
                JsonNode root = objectMapper.readTree(editorStateJson);
                formStateNode = root.get("formState");
            } catch (Exception ignored) {
            }
        }

        switch (editorType) {
            case "ID_PHOTO_V1":
                return exportIdPhotoV1(templateCode, versionSemver, baseZipBytes, formStateNode);
            case "STYLE_PORTRAIT_V1":
                return exportStylePortraitV1(templateCode, versionSemver, baseZipBytes, formStateNode);
            default:
                // 未知类型，直接返回原始 ZIP
                return baseZipBytes;
        }
    }

    // ---------------------------------------------
    // ID_PHOTO_V1 Adapter
    // ---------------------------------------------

    private byte[] exportIdPhotoV1(
            String templateCode,
            String versionSemver,
            byte[] baseZipBytes,
            JsonNode formStateNode
    ) throws IOException {
        Map<String, byte[]> overrides = new HashMap<>();
        List<String> deletePrefixes = new ArrayList<>();

        // 1) manifest.json
        ObjectNode manifest = buildBaseManifest(templateCode, versionSemver);
        overrides.put("manifest.json", objectMapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(manifest));

        // 2) rules.json (segmentation from formState)
        ObjectNode rules = objectMapper.createObjectNode();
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
        overrides.put("rules.json", objectMapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(rules));

        // 3) 背景图：assets/bg.{ext}
        // 预期 formState.background 结构示例：
        // {
        //   "ref": "draftAsset://123" | "http://..." | "/storage/designer/assets/...",
        //   "ext": "png"
        // }
        if (formStateNode != null && formStateNode.has("background")) {
            JsonNode bg = formStateNode.get("background");
            String ref = null;
            if (bg.has("ref")) {
                ref = bg.get("ref").asText();
            } else if (bg.has("assetRef")) {
                ref = bg.get("assetRef").asText();
            }
            if (ref != null && !ref.isEmpty()) {
                String ext = bg.has("ext") ? bg.get("ext").asText() : "png";
                if (!ext.startsWith(".")) {
                    ext = "." + ext;
                }
                byte[] bgBytes = draftAssetsResolver.resolve(ref);
                overrides.put("assets/bg" + ext, bgBytes);
                // 删除 baseZip 中所有 assets/bg.* 相关文件
                deletePrefixes.add("assets/bg");
            }
        }

        return ZipUtil.mergeZip(baseZipBytes, overrides, deletePrefixes);
    }

    // ---------------------------------------------
    // STYLE_PORTRAIT_V1 Adapter
    // ---------------------------------------------

    private byte[] exportStylePortraitV1(
            String templateCode,
            String versionSemver,
            byte[] baseZipBytes,
            JsonNode formStateNode
    ) throws IOException {
        Map<String, byte[]> overrides = new HashMap<>();
        List<String> deletePrefixes = new ArrayList<>();

        // 1) manifest.json
        ObjectNode manifest = buildBaseManifest(templateCode, versionSemver);
        overrides.put("manifest.json", objectMapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(manifest));

        // 2) rules.json (ai.variants from formState.ai.variants)
        ObjectNode rules = objectMapper.createObjectNode();
        rules.put("pipelineMode", "B_IMG2IMG");
        ObjectNode aiNode = rules.putObject("ai");
        aiNode.put("timeoutMs", 30000);
        ArrayNode variantsNode = aiNode.putArray("variants");

        if (formStateNode != null && formStateNode.has("ai") && formStateNode.get("ai").has("variants")) {
            JsonNode variants = formStateNode.get("ai").get("variants");
            if (variants.isArray()) {
                int variantIndex = 0;
                for (JsonNode v : variants) {
                    ObjectNode vNode = variantsNode.addObject();
                    vNode.put("name", v.has("name") ? v.get("name").asText() : "");
                    vNode.put("prompt", v.has("prompt") ? v.get("prompt").asText() : "");

                    // styleImages：从 formState 中解析引用，写入 assets/styles/{variant}_{idx}.{ext}
                    ArrayNode styleImagesNode = vNode.putArray("styleImages");
                    JsonNode styleImagesSource = null;
                    if (v.has("styleImages")) {
                        styleImagesSource = v.get("styleImages");
                    } else if (v.has("styleImage")) {
                        // 单个字段也包装成数组处理
                        ArrayNode single = objectMapper.createArrayNode();
                        single.add(v.get("styleImage").asText());
                        styleImagesSource = single;
                    }

                    if (styleImagesSource != null && styleImagesSource.isArray()) {
                        int imgIndex = 0;
                        for (JsonNode imgNode : styleImagesSource) {
                            String ref = imgNode.asText();
                            if (ref == null || ref.isEmpty()) {
                                continue;
                            }
                            // 允许 styleImage 直接是 draftAsset://id 或 http(s)/本地 URL
                            String ext = "png";
                            // 若 JSON 中带有扩展名信息，可以在后续扩展，这里默认 png
                            byte[] bytes = draftAssetsResolver.resolve(ref);
                            String targetPath = String.format("assets/styles/variant%d_%d.%s",
                                    variantIndex + 1, imgIndex + 1, ext);
                            styleImagesNode.add(targetPath);
                            overrides.put(targetPath, bytes);
                            imgIndex++;
                        }
                    }

                    ObjectNode paramsNode = vNode.putObject("parameters");
                    JsonNode params = v.get("parameters");
                    if (params != null && params.isObject()) {
                        paramsNode.put("size", params.has("size") ? params.get("size").asText() : "1024x1024");
                        paramsNode.put("watermark", params.has("watermark") ? params.get("watermark").asText() : "none");
                        paramsNode.put("enable_interleave",
                                params.has("enable_interleave") && params.get("enable_interleave").asBoolean(false));
                        paramsNode.put("n", params.has("n") ? params.get("n").asInt(1) : 1);
                    } else {
                        paramsNode.put("size", "1024x1024");
                        paramsNode.put("watermark", "none");
                        paramsNode.put("enable_interleave", false);
                        paramsNode.put("n", 1);
                    }

                    variantIndex++;
                }
            }
        }

        overrides.put("rules.json", objectMapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(rules));

        // 删除 baseZip 中所有 assets/styles/ 前缀的文件
        deletePrefixes.add("assets/styles/");

        return ZipUtil.mergeZip(baseZipBytes, overrides, deletePrefixes);
    }

    // ---------------------------------------------
    // Helpers
    // ---------------------------------------------

    private ObjectNode buildBaseManifest(String templateCode, String versionSemver) {
        ObjectNode manifest = objectMapper.createObjectNode();
        manifest.put("manifestVersion", 1);
        manifest.put("templateCode", templateCode);
        manifest.put("versionSemver", versionSemver);

        // assets 配置：规则和 flow 可以在外部根据需要扩展，这里仅给出基础结构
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

        return manifest;
    }
}

