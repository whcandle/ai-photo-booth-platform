package com.mg.platform.service.designer.type;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.mg.platform.common.util.ZipUtil;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 复用来源：TemplateDesignerService.generateRuntimeFilesForDraft — STYLE_PORTRAIT_V1 / NEW_DESIGNER_TYPE 共用分支；
 * TemplateDesignerExportService.exportStylePortraitV1。
 * <p>NEW_DESIGNER_TYPE 在注册表中与本策略同一实例绑定。</p>
 */
@Component
public class StylePortraitTemplateTypeStrategy implements TemplateTypeStrategy {

    @Override
    public String primaryDesignerTypeKey() {
        return "STYLE_PORTRAIT_V1";
    }

    @Override
    public void generateRuntimeFiles(TemplateTypeRuntimeContext ctx) throws IOException {
        ObjectMapper objectMapper = ctx.getObjectMapper();
        ObjectNode manifest =
                DesignerManifestSupport.buildRuntimeManifestNode(ctx.getDraft(), ctx.getVersionSemver(), objectMapper, null);

        ObjectNode assetsNode = manifest.putObject("assets");
        assetsNode.put("basePath", "assets");
        assetsNode.put("rules", "rules.json");
        assetsNode.put("flow", "flow.json");

        ObjectNode rules = objectMapper.createObjectNode();
        ObjectNode flow = objectMapper.createObjectNode();
        flow.put("version", 1);
        flow.putArray("steps");

        JsonNode formStateNode = null;
        if (ctx.getDraft().getEditorStateJson() != null) {
            try {
                JsonNode root = objectMapper.readTree(ctx.getDraft().getEditorStateJson());
                formStateNode = root.get("formState");
            } catch (Exception ignored) {
            }
        }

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
                    String negativePrompt = v.has("negativePrompt") ? v.get("negativePrompt").asText("") : "";
                    vNode.put("negative_prompt", negativePrompt);
                    // Backward-compat for downstream consumers still reading camelCase.
                    vNode.put("negativePrompt", negativePrompt);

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

        Files.createDirectories(ctx.getTempDir());
        Files.writeString(ctx.getTempDir().resolve("manifest.json"),
                objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(manifest));
        Files.writeString(ctx.getTempDir().resolve("rules.json"),
                objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(rules));
        Files.writeString(ctx.getTempDir().resolve("flow.json"),
                objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(flow));
    }

    @Override
    public byte[] exportZip(TemplateTypeExportContext ctx) throws IOException {
        ObjectMapper objectMapper = ctx.getObjectMapper();
        JsonNode formStateNode = ctx.getFormStateNode();

        Map<String, byte[]> overrides = new HashMap<>();
        List<String> deletePrefixes = new ArrayList<>();

        JsonNode baselineManifest =
                DesignerManifestSupport.readManifestJsonFromZip(ctx.getBaseZipBytes(), objectMapper);
        ObjectNode manifest =
                DesignerManifestSupport.buildExportManifestNode(
                        ctx.getTemplateCode(), ctx.getVersionSemver(), objectMapper, baselineManifest);
        overrides.put("manifest.json", objectMapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(manifest));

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
                    String negativePrompt = v.has("negativePrompt") ? v.get("negativePrompt").asText("") : "";
                    vNode.put("negative_prompt", negativePrompt);
                    // Backward-compat for downstream consumers still reading camelCase.
                    vNode.put("negativePrompt", negativePrompt);

                    ArrayNode styleImagesNode = vNode.putArray("styleImages");
                    JsonNode styleImagesSource = null;
                    if (v.has("styleImages")) {
                        styleImagesSource = v.get("styleImages");
                    } else if (v.has("styleImage")) {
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
                            String ext = "png";
                            byte[] bytes = ctx.getDraftAssetsResolver().resolve(ref);
                            // ZIP entry 仍在 assets/styles/；rules.styleImages 须相对 manifest.assets.basePath（默认 assets），
                            // 供 image-pipeline img2img：assets_dir / style_rel_path，避免 assets/assets/styles/...
                            String zipEntryPath = String.format("assets/styles/variant%d_%d.%s",
                                    variantIndex + 1, imgIndex + 1, ext);
                            String styleRelToBasePath = String.format("styles/variant%d_%d.%s",
                                    variantIndex + 1, imgIndex + 1, ext);
                            styleImagesNode.add(styleRelToBasePath);
                            overrides.put(zipEntryPath, bytes);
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

        deletePrefixes.add("assets/styles/");

        return ZipUtil.mergeZip(ctx.getBaseZipBytes(), overrides, deletePrefixes);
    }
}
