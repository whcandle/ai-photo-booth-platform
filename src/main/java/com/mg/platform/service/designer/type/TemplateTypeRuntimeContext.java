package com.mg.platform.service.designer.type;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mg.platform.domain.TemplateDraft;
import lombok.Builder;
import lombok.Value;

import java.nio.file.Path;

@Value
@Builder
public class TemplateTypeRuntimeContext {
    TemplateDraft draft;
    Path tempDir;
    String versionSemver;
    ObjectMapper objectMapper;
}
