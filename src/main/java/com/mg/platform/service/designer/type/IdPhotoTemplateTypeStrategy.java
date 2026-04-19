package com.mg.platform.service.designer.type;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.mg.platform.common.util.ZipUtil;
import lombok.extern.slf4j.Slf4j;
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
@Slf4j
@Component
public class IdPhotoTemplateTypeStrategy implements TemplateTypeStrategy {

    @Override
    public String primaryDesignerTypeKey() {
        return "ID_PHOTO_V1";
    }

    @Override
    public void generateRuntimeFiles(TemplateTypeRuntimeContext ctx) throws IOException {
        ObjectMapper objectMapper = ctx.getObjectMapper();
        JsonNode formStateNode = extractFormStateNode(ctx.getDraft().getEditorStateJson(), objectMapper);
        ObjectNode manifest =
                DesignerManifestSupport.buildRuntimeManifestNode(ctx.getDraft(), ctx.getVersionSemver(), objectMapper, null);
        applyBackgroundFilename(manifest, resolveBackgroundFilename(formStateNode));

        ObjectNode assetsNode = manifest.putObject("assets");
        assetsNode.put("basePath", "assets");
        assetsNode.put("rules", "rules.json");
        assetsNode.put("flow", "flow.json");

        ObjectNode rules = objectMapper.createObjectNode();
        ObjectNode flow = objectMapper.createObjectNode();
        flow.put("version", 1);
        flow.putArray("steps");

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
        patchManifestPrimaryPhotoFromFormState(manifest, formStateNode, baselineManifest, objectMapper);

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
                applyBackgroundFilename(manifest, "bg" + ext);
            }
        }
        overrides.put("manifest.json", objectMapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(manifest));

        return ZipUtil.mergeZip(ctx.getBaseZipBytes(), overrides, deletePrefixes);
    }

    private JsonNode extractFormStateNode(String editorStateJson, ObjectMapper objectMapper) {
        if (editorStateJson == null || editorStateJson.isBlank()) {
            return null;
        }
        try {
            JsonNode root = objectMapper.readTree(editorStateJson);
            return root.get("formState");
        } catch (Exception ignored) {
            return null;
        }
    }

    private String resolveBackgroundFilename(JsonNode formStateNode) {
        if (formStateNode == null || !formStateNode.has("background")) {
            return "bg.png";
        }
        JsonNode bg = formStateNode.get("background");
        String ext = "png";
        if (bg != null && bg.isObject() && bg.has("ext")) {
            ext = bg.get("ext").asText("png");
        } else if (bg != null && bg.isTextual()) {
            ext = extensionFromRaw(bg.asText());
        }
        ext = normalizeExtension(ext);
        return "bg." + ext;
    }

    private String extensionFromRaw(String raw) {
        if (raw == null || raw.isBlank()) {
            return "png";
        }
        String cleaned = raw.split("\\?")[0].split("#")[0];
        int lastDot = cleaned.lastIndexOf('.');
        if (lastDot < 0 || lastDot == cleaned.length() - 1) {
            return "png";
        }
        return cleaned.substring(lastDot + 1);
    }

    private String normalizeExtension(String rawExt) {
        String ext = rawExt == null ? "png" : rawExt.trim().toLowerCase();
        if (ext.startsWith(".")) {
            ext = ext.substring(1);
        }
        if (ext.isBlank()) {
            return "png";
        }
        if ("jpeg".equals(ext)) {
            return "jpg";
        }
        return ext;
    }

    private void applyBackgroundFilename(ObjectNode manifest, String backgroundFilename) {
        if (manifest == null || backgroundFilename == null || backgroundFilename.isBlank()) {
            return;
        }
        JsonNode composeNode = manifest.get("compose");
        if (composeNode instanceof ObjectNode compose) {
            compose.put("background", backgroundFilename);
        }
    }

    /**
     * 将编辑器 formState 中的 {@code output} 与 {@code compose.photos[0]} 写入导出 manifest；
     * 缺字段时回退到基线 manifest 或当前 manifest 默认值，不改动 rules.json 的 segmentation 生成逻辑。
     */
    private void patchManifestPrimaryPhotoFromFormState(
            ObjectNode manifest,
            JsonNode formStateNode,
            JsonNode baselineManifest,
            ObjectMapper objectMapper) {
        JsonNode baselineOut = baselineManifest != null && baselineManifest.has("output")
                ? baselineManifest.get("output")
                : null;
        int outW = readPositiveInt(manifest.get("output"), "width", 1024);
        int outH = readPositiveInt(manifest.get("output"), "height", 1024);
        String outFmt = readNonBlankText(manifest.get("output"), "format", "png");
        if (baselineOut != null && baselineOut.isObject()) {
            outW = readPositiveInt(baselineOut, "width", outW);
            outH = readPositiveInt(baselineOut, "height", outH);
            outFmt = readNonBlankText(baselineOut, "format", outFmt);
        }
        if (formStateNode != null && formStateNode.has("output") && formStateNode.get("output").isObject()) {
            JsonNode fo = formStateNode.get("output");
            if (fo.has("width")) {
                outW = Math.max(1, fo.get("width").asInt(outW));
            }
            if (fo.has("height")) {
                outH = Math.max(1, fo.get("height").asInt(outH));
            }
            if (fo.has("format")) {
                String f = readNonBlankText(fo, "format", outFmt);
                outFmt = f.isBlank() ? outFmt : f;
            }
        }
        ObjectNode outputNode = manifest.has("output") && manifest.get("output").isObject()
                ? (ObjectNode) manifest.get("output")
                : manifest.putObject("output");
        outputNode.put("width", outW);
        outputNode.put("height", outH);
        outputNode.put("format", outFmt.isBlank() ? "png" : outFmt);

        ObjectNode compose = manifest.has("compose") && manifest.get("compose").isObject()
                ? (ObjectNode) manifest.get("compose")
                : manifest.putObject("compose");
        ArrayNode photos;
        if (compose.has("photos") && compose.get("photos").isArray()) {
            photos = (ArrayNode) compose.get("photos");
        } else {
            photos = compose.putArray("photos");
        }
        ObjectNode slot0;
        if (photos.size() > 0 && photos.get(0).isObject()) {
            slot0 = photos.get(0).deepCopy();
        } else {
            slot0 = objectMapper.createObjectNode();
            slot0.put("id", "p1");
            slot0.put("source", "raw");
            slot0.put("x", 0);
            slot0.put("y", 0);
            slot0.put("w", Math.min(960, outW));
            slot0.put("h", Math.min(1280, outH));
            slot0.put("fit", "cover");
            slot0.put("z", 0);
        }
        if (formStateNode != null && formStateNode.has("compose") && formStateNode.get("compose").isObject()) {
            JsonNode fc = formStateNode.get("compose");
            if (fc.has("photos") && fc.get("photos").isArray() && fc.get("photos").size() > 0) {
                JsonNode fp = fc.get("photos").get(0);
                if (fp != null && fp.isObject()) {
                    mergePrimaryPhotoFields(slot0, fp);
                }
            }
        }
        normalizePrimaryPhotoSlot(slot0, outW, outH);
        if (photos.size() == 0) {
            photos.add(slot0);
        } else {
            photos.set(0, slot0);
        }
        log.info(
                "[id-photo-export] template={} output={}x{} format={} photo0=id:{} source:{} x:{} y:{} w:{} h:{} fit:{} z:{}",
                manifest.path("templateCode").asText(""),
                outW,
                outH,
                outFmt,
                slot0.path("id").asText(""),
                slot0.path("source").asText(""),
                slot0.path("x").asInt(),
                slot0.path("y").asInt(),
                slot0.path("w").asInt(),
                slot0.path("h").asInt(),
                slot0.path("fit").asText(""),
                slot0.path("z").asInt());
    }

    private static void mergePrimaryPhotoFields(ObjectNode slot0, JsonNode fp) {
        if (fp.has("id")) {
            slot0.put("id", fp.get("id").asText(slot0.path("id").asText("p1")));
        }
        if (fp.has("source")) {
            slot0.put("source", fp.get("source").asText(slot0.path("source").asText("cutout")));
        }
        if (fp.has("x")) {
            slot0.put("x", Math.max(0, fp.get("x").asInt(slot0.path("x").asInt(0))));
        }
        if (fp.has("y")) {
            slot0.put("y", Math.max(0, fp.get("y").asInt(slot0.path("y").asInt(0))));
        }
        if (fp.has("w")) {
            slot0.put("w", Math.max(1, fp.get("w").asInt(slot0.path("w").asInt(1))));
        }
        if (fp.has("h")) {
            slot0.put("h", Math.max(1, fp.get("h").asInt(slot0.path("h").asInt(1))));
        }
        if (fp.has("fit")) {
            String fit = fp.get("fit").asText("cover").trim().toLowerCase();
            slot0.put("fit", "contain".equals(fit) ? "contain" : "cover");
        }
        if (fp.has("z")) {
            slot0.put("z", fp.get("z").asInt(slot0.path("z").asInt(0)));
        }
    }

    private static void normalizePrimaryPhotoSlot(ObjectNode slot0, int outW, int outH) {
        if (!slot0.has("id") || slot0.get("id").asText("").isBlank()) {
            slot0.put("id", "p1");
        }
        if (!slot0.has("source") || slot0.get("source").asText("").isBlank()) {
            slot0.put("source", "cutout");
        }
        int x = Math.max(0, slot0.path("x").asInt(0));
        int y = Math.max(0, slot0.path("y").asInt(0));
        int w = Math.max(1, slot0.path("w").asInt(1));
        int h = Math.max(1, slot0.path("h").asInt(1));
        slot0.put("x", x);
        slot0.put("y", y);
        slot0.put("w", w);
        slot0.put("h", h);
        String fit = slot0.path("fit").asText("cover").trim().toLowerCase();
        slot0.put("fit", "contain".equals(fit) ? "contain" : "cover");
        if (!slot0.has("z")) {
            slot0.put("z", 0);
        }
    }

    private static int readPositiveInt(JsonNode parent, String field, int defaultValue) {
        if (parent == null || !parent.isObject() || !parent.has(field)) {
            return defaultValue;
        }
        int v = parent.get(field).asInt(defaultValue);
        return v < 1 ? defaultValue : v;
    }

    private static String readNonBlankText(JsonNode parent, String field, String defaultValue) {
        if (parent == null || !parent.isObject() || !parent.has(field)) {
            return defaultValue == null ? "" : defaultValue;
        }
        String s = parent.get(field).asText(defaultValue == null ? "" : defaultValue);
        return s == null ? "" : s.trim();
    }
}
