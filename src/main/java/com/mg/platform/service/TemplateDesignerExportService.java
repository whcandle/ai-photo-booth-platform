package com.mg.platform.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mg.platform.service.designer.type.TemplateTypeExportContext;
import com.mg.platform.service.designer.type.TemplateTypeRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.io.IOException;

/**
 * Export designer-edited templates into final ZIP packages based on editorType.
 *
 * <p>分发至 {@link com.mg.platform.service.designer.type.TemplateTypeStrategy#exportZip}，
 * 注册关系见 {@link com.mg.platform.service.designer.config.DesignerTemplateTypeConfiguration}。</p>
 */
@Service
@RequiredArgsConstructor
public class TemplateDesignerExportService {

    private final DraftAssetsResolver draftAssetsResolver;
    private final TemplateTypeRoutingService templateTypeRoutingService;
    private final TemplateTypeRegistry templateTypeRegistry;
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

        TemplateTypeExportContext ctx = TemplateTypeExportContext.builder()
                .templateCode(templateCode)
                .versionSemver(versionSemver)
                .baseZipBytes(baseZipBytes)
                .editorStateJson(editorStateJson)
                .formStateNode(formStateNode)
                .draftAssetsResolver(draftAssetsResolver)
                .objectMapper(objectMapper)
                .build();

        String registryKey = templateTypeRoutingService.resolveRegistryKey(editorType);
        return templateTypeRegistry.resolve(registryKey).exportZip(ctx);
    }
}
