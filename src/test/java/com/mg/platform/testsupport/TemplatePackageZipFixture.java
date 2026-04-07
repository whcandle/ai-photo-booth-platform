package com.mg.platform.testsupport;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** 管理端创建版本校验用的最小合法模板 ZIP。 */
public final class TemplatePackageZipFixture {

    private TemplatePackageZipFixture() {}

    public static byte[] minimalValidZip(String templateCode, String versionSemver) {
        try {
            String manifest =
                    String.format(
                            "{\"manifestVersion\":1,\"templateCode\":\"%s\",\"versionSemver\":\"%s\"}",
                            escapeJson(templateCode), escapeJson(versionSemver));
            Map<String, String> entries = new LinkedHashMap<>();
            entries.put("manifest.json", manifest);
            entries.put("rules.json", "{\"steps\":[{\"capability\":\"IMG2IMG\"}]}");
            entries.put("flow.json", "{\"version\":1,\"steps\":[]}");
            entries.put("ai.json", "{}");
            entries.put("assets/.keep", "");
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            try (ZipOutputStream zos = new ZipOutputStream(baos)) {
                for (Map.Entry<String, String> e : entries.entrySet()) {
                    zos.putNextEntry(new ZipEntry(e.getKey()));
                    zos.write(e.getValue().getBytes(StandardCharsets.UTF_8));
                    zos.closeEntry();
                }
            }
            return baos.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static String escapeJson(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
