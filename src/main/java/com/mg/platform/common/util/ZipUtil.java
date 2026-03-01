package com.mg.platform.common.util;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Utility for merging ZIP files with overrides and deletions.
 *
 * <p>Rules:
 * <ul>
 *   <li>For each entry in base ZIP:
 *     <ul>
 *       <li>If entry path is in {@code overrides} -> skip (will be written from overrides later)</li>
 *       <li>If entry path starts with any prefix in {@code deletePrefixes} -> skip</li>
 *       <li>Otherwise copy as-is to output</li>
 *     </ul>
 *   </li>
 *   <li>Finally write all entries from {@code overrides} into the output ZIP</li>
 * </ul>
 *
 * <p>Security: entry names are validated to prevent Zip Slip:
 * <ul>
 *   <li>No absolute paths</li>
 *   <li>No ".." path segments</li>
 * </ul>
 */
public final class ZipUtil {

    private ZipUtil() {
        // utility class
    }

    public static byte[] mergeZip(byte[] baseZipBytes,
                                  Map<String, byte[]> overrides,
                                  List<String> deletePrefixes) throws IOException {
        if (baseZipBytes == null) {
            throw new IllegalArgumentException("baseZipBytes must not be null");
        }
        if (overrides == null) {
            throw new IllegalArgumentException("overrides must not be null");
        }
        if (deletePrefixes == null) {
            throw new IllegalArgumentException("deletePrefixes must not be null");
        }

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(baos)) {
            // 1) copy entries from base zip
            try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(baseZipBytes))) {
                ZipEntry entry;
                byte[] buffer = new byte[8192];
                Set<String> overrideNames = overrides.keySet();

                while ((entry = zis.getNextEntry()) != null) {
                    String name = entry.getName();

                    if (!isSafeEntryName(name)) {
                        // skip unsafe entry
                        zis.closeEntry();
                        continue;
                    }

                    // skip overridden entries
                    if (overrideNames.contains(name)) {
                        zis.closeEntry();
                        continue;
                    }

                    // skip deleted prefixes
                    if (startsWithAnyPrefix(name, deletePrefixes)) {
                        zis.closeEntry();
                        continue;
                    }

                    // copy entry
                    ZipEntry newEntry = new ZipEntry(name);
                    zos.putNextEntry(newEntry);
                    int len;
                    while ((len = zis.read(buffer)) > 0) {
                        zos.write(buffer, 0, len);
                    }
                    zos.closeEntry();
                    zis.closeEntry();
                }
            }

            // 2) write overrides
            for (Map.Entry<String, byte[]> overrideEntry : overrides.entrySet()) {
                String name = overrideEntry.getKey();
                if (!isSafeEntryName(name)) {
                    continue;
                }
                ZipEntry newEntry = new ZipEntry(name);
                zos.putNextEntry(newEntry);
                byte[] data = overrideEntry.getValue();
                if (data != null && data.length > 0) {
                    zos.write(data);
                }
                zos.closeEntry();
            }
        }

        return baos.toByteArray();
    }

    private static boolean startsWithAnyPrefix(String name, List<String> prefixes) {
        for (String prefix : prefixes) {
            if (prefix != null && !prefix.isEmpty() && name.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Basic Zip Slip protection:
     * - no absolute paths
     * - no ".." segments
     */
    private static boolean isSafeEntryName(String name) {
        if (name == null || name.isEmpty()) {
            return false;
        }
        // disallow absolute paths
        if (name.startsWith("/") || name.startsWith("\\")) {
            return false;
        }
        // normalize separators and check for ".."
        String normalized = name.replace('\\', '/');
        if (normalized.contains("..")) {
            return false;
        }
        return true;
    }
}

