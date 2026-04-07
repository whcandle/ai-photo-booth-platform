package com.mg.platform.service.designer.type;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.mg.platform.domain.Template;
import com.mg.platform.domain.TemplateDraft;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
class DesignerManifestSupportTest {

    private final ObjectMapper om = new ObjectMapper();

    @Test
    void buildExportManifestNode_fillsDefaultPhotoWhenNoBaseline() {
        ObjectNode m = DesignerManifestSupport.buildExportManifestNode("tpl_x", "1.0.0", om, null);
        ArrayNode photos = (ArrayNode) m.get("compose").get("photos");
        assertEquals(1, photos.size());
        assertEquals("p1", photos.get(0).get("id").asText());
        assertEquals("raw", photos.get(0).get("source").asText());
        assertEquals(960, photos.get(0).get("w").asInt());
        assertEquals(1280, photos.get(0).get("h").asInt());
    }

    @Test
    void buildExportManifestNode_mergesBaselinePhotos() throws Exception {
        ObjectNode baseline = om.createObjectNode();
        ObjectNode compose = baseline.putObject("compose");
        ArrayNode bp = compose.putArray("photos");
        ObjectNode slot = om.createObjectNode();
        slot.put("id", "px");
        slot.put("source", "raw");
        slot.put("x", 1);
        slot.put("y", 2);
        slot.put("w", 100);
        slot.put("h", 200);
        slot.put("fit", "contain");
        slot.put("z", 3);
        bp.add(slot);

        ObjectNode m = DesignerManifestSupport.buildExportManifestNode("tpl_x", "1.0.0", om, baseline);
        assertEquals("px", m.get("compose").get("photos").get(0).get("id").asText());
        assertEquals("contain", m.get("compose").get("photos").get(0).get("fit").asText());
    }

    @Test
    void readManifestJsonFromZip_readsRootManifest() throws Exception {
        byte[] zip = zipBytes("manifest.json", "{\"templateCode\":\"c\",\"versionSemver\":\"1.0.0\"}");
        JsonNode root = DesignerManifestSupport.readManifestJsonFromZip(zip, om);
        assertNotNull(root);
        assertEquals("c", root.get("templateCode").asText());
    }

    @Test
    void buildRuntimeManifestNode_usesBaselineFromDraftPath() {
        Template t = new Template();
        t.setCode("tpl_t");
        TemplateDraft d = new TemplateDraft();
        d.setTemplate(t);

        ObjectNode baseline = om.createObjectNode();
        ArrayNode photos = baseline.putObject("compose").putArray("photos");
        photos.addObject().put("id", "b1").put("source", "cutout");

        ObjectNode m = DesignerManifestSupport.buildRuntimeManifestNode(d, "0.1.0", om, baseline);
        assertEquals("cutout", m.get("compose").get("photos").get(0).get("source").asText());
    }

    private static byte[] zipBytes(String entryName, String json) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(bos)) {
            zos.putNextEntry(new ZipEntry(entryName));
            zos.write(json.getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
        }
        return bos.toByteArray();
    }
}
