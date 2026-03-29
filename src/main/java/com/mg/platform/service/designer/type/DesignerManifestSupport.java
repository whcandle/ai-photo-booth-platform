package com.mg.platform.service.designer.type;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.mg.platform.domain.TemplateDraft;

/**
 * Manifest JSON 构建：分别从原 {@code TemplateDesignerService.buildManifestNode} 与
 * {@code TemplateDesignerExportService.buildBaseManifest} 抽取，供策略复用。
 */
public final class DesignerManifestSupport {

    private DesignerManifestSupport() {}

    /** 复用来源：TemplateDesignerService.buildManifestNode */
    public static ObjectNode buildRuntimeManifestNode(TemplateDraft draft, String versionSemver, ObjectMapper objectMapper) {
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

        return manifest;
    }

    /** 复用来源：TemplateDesignerExportService.buildBaseManifest */
    public static ObjectNode buildExportManifestNode(String templateCode, String versionSemver, ObjectMapper objectMapper) {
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

        return manifest;
    }
}
