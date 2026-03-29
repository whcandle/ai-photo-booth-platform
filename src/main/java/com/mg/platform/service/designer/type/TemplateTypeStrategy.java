package com.mg.platform.service.designer.type;

import java.io.IOException;

/**
 * Per-designerType runtime + export behavior.
 * <p>逻辑由原 TemplateDesignerService.generateRuntimeFilesForDraft 与
 * TemplateDesignerExportService.exportZip 分支迁入对应实现类。</p>
 */
public interface TemplateTypeStrategy {

    String primaryDesignerTypeKey();

    void generateRuntimeFiles(TemplateTypeRuntimeContext ctx) throws IOException;

    byte[] exportZip(TemplateTypeExportContext ctx) throws IOException;
}
