package com.mg.platform.service;

import com.mg.platform.domain.TemplateDraftAsset;
import com.mg.platform.repo.TemplateDraftAssetRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpMethod;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.stream.Stream;

/**
 * Resolve draft assets either from local storage or remote URLs.
 *
 * Supported refs:
 * - {@code draftAsset://{id}}: lookup {@link TemplateDraftAsset} by id and use its storageUrl
 * - direct storageUrl: local path mapping or http(s) URL
 *
 * Safety:
 * - Enforces max size (e.g. 20MB)
 * - Uses request timeouts (via RestTemplate configuration)
 */
@Service
@RequiredArgsConstructor
public class DraftAssetsResolver {

    private static final long MAX_BYTES = 20L * 1024 * 1024; // 20 MB

    private final TemplateDraftAssetRepository assetRepository;
    private final RestTemplate restTemplate;

    @Value("${designer.storage.base-path:./storage/designer}")
    private String storageBasePath;

    /**
     * Resolve asset reference to raw bytes.
     *
     * @param ref draftAsset://{id} or direct storageUrl (local or http(s))
     */
    public byte[] resolve(String ref) throws IOException {
        if (ref == null || ref.isEmpty()) {
            throw new IllegalArgumentException("ref must not be null or empty");
        }

        String storageUrl;
        if (ref.startsWith("draftAsset://")) {
            Long id = parseDraftAssetId(ref);
            TemplateDraftAsset asset = assetRepository.findById(id)
                    .orElseThrow(() -> new RuntimeException("Draft asset not found: " + id));
            storageUrl = asset.getStorageUrl();
        } else {
            storageUrl = ref;
        }

        if (storageUrl == null || storageUrl.isEmpty()) {
            throw new RuntimeException("Storage URL is empty for ref: " + ref);
        }

        if (isHttpUrl(storageUrl)) {
            return downloadHttp(storageUrl);
        } else {
            return readLocal(storageUrl);
        }
    }

    private Long parseDraftAssetId(String ref) {
        String idPart = ref.substring("draftAsset://".length());
        try {
            return Long.parseLong(idPart);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid draftAsset ref: " + ref, e);
        }
    }

    private boolean isHttpUrl(String url) {
        String lower = url.toLowerCase();
        return lower.startsWith("http://") || lower.startsWith("https://");
    }

    private byte[] readLocal(String storageUrl) throws IOException {
        Path path = resolveLocalAssetPath(storageUrl);
        if (!Files.exists(path)) {
            Path legacy = tryResolveLegacyAssetsStylesRef(storageUrl);
            if (legacy != null && Files.exists(legacy)) {
                path = legacy;
            } else {
                throw new IOException("Local asset file not found: " + path);
            }
        }

        long size = Files.size(path);
        if (size > MAX_BYTES) {
            throw new IOException("Local asset exceeds max size: " + size + " bytes");
        }

        return Files.readAllBytes(path);
    }

    private Path resolveLocalAssetPath(String storageUrl) {
        if (storageUrl.startsWith("/storage/designer/")) {
            String relative = storageUrl.replaceFirst("^/storage/designer/", "");
            return Paths.get(storageBasePath, relative);
        }
        return Paths.get(storageUrl);
    }

    /**
     * 旧版控制台把 style 图写成 {@code assets/styles/{uuid}_file.png}，会被当成相对 cwd 路径。
     * 实际文件在 {@code {storageBasePath}/assets/{draftId}/{uuid}_file.png}，按文件名在 assets/* 下搜索一次。
     */
    private Path tryResolveLegacyAssetsStylesRef(String storageUrl) throws IOException {
        String norm = storageUrl.replace('\\', '/');
        if (!norm.startsWith("assets/styles/")) {
            return null;
        }
        String fileName = Paths.get(norm).getFileName().toString();
        if (fileName.isBlank()) {
            return null;
        }
        Path assetsRoot = Paths.get(storageBasePath, "assets");
        if (!Files.isDirectory(assetsRoot)) {
            return null;
        }
        try (Stream<Path> stream = Files.list(assetsRoot)) {
            return stream
                    .filter(Files::isDirectory)
                    .map(d -> d.resolve(fileName))
                    .filter(Files::isRegularFile)
                    .findFirst()
                    .orElse(null);
        }
    }

    private byte[] downloadHttp(String url) throws IOException {
        try {
            return restTemplate.execute(
                    url,
                    HttpMethod.GET,
                    null,
                    (ClientHttpResponse response) -> {
                        if (!response.getStatusCode().is2xxSuccessful()) {
                            throw new IOException("HTTP " + response.getStatusCode().value() + " when downloading asset: " + url);
                        }
                        try (InputStream in = response.getBody();
                             ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
                            byte[] buffer = new byte[8192];
                            long total = 0;
                            int len;
                            while (in != null && (len = in.read(buffer)) != -1) {
                                total += len;
                                if (total > MAX_BYTES) {
                                    throw new IOException("Remote asset exceeds max size: " + total + " bytes");
                                }
                                baos.write(buffer, 0, len);
                            }
                            return baos.toByteArray();
                        }
                    }
            );
        } catch (Exception e) {
            throw new IOException("Failed to download asset: " + url + " - " + e.getMessage(), e);
        }
    }
}

