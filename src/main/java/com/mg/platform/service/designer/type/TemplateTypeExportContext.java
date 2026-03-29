package com.mg.platform.service.designer.type;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mg.platform.service.DraftAssetsResolver;
import lombok.Builder;
import lombok.Value;

@Value
@Builder
public class TemplateTypeExportContext {
    String templateCode;
    String versionSemver;
    byte[] baseZipBytes;
    String editorStateJson;
    JsonNode formStateNode;
    DraftAssetsResolver draftAssetsResolver;
    ObjectMapper objectMapper;
}
