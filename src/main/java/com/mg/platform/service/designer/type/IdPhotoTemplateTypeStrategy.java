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
 * 复用来源：TemplateDesignerService.generateRuntimeFilesForDraft — ID_PHOTO_V1 分支；
 * TemplateDesignerExportService.exportIdPhotoV1。
 */
@Component
public class IdPhotoTemplateTypeStrategy implements TemplateTypeStrategy {

    @Override
    public String primaryDesignerTypeKey() {
        return "ID_PHOTO_V1";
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
                byte[] bgBytes = ctx.getDraftAssetsResolver().resolve(ref);
                overrides.put("assets/bg" + ext, bgBytes);
                deletePrefixes.add("assets/bg");
            }
        }

        return ZipUtil.mergeZip(ctx.getBaseZipBytes(), overrides, deletePrefixes);
    }
}
