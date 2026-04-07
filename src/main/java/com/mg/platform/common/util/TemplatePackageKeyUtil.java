package com.mg.platform.common.util;

import java.net.URI;

/**
 * 从持久化 {@code package_url}（http/https）解析 OSS 风格 object key 路径，与设备侧归一化规则一致。
 */
public final class TemplatePackageKeyUtil {

    private TemplatePackageKeyUtil() {}

    /**
     * 从 URL 取 path 并去掉前导 {@code /}，例如
     * {@code https://bucket.oss-cn-beijing.aliyuncs.com/templates/a/b.zip} → {@code templates/a/b.zip}。
     * 非法 URL 或空 path 返回 {@code null}。
     */
    public static String extractPathFromHttpUrl(String url) {
        if (url == null) {
            return null;
        }
        String t = url.trim();
        if (t.isEmpty()) {
            return null;
        }
        if (!t.startsWith("http://") && !t.startsWith("https://")) {
            return null;
        }
        try {
            URI uri = URI.create(t);
            String path = uri.getPath();
            if (path == null || path.isBlank()) {
                return null;
            }
            if (path.startsWith("/")) {
                path = path.substring(1);
            }
            return path.isEmpty() ? null : path;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
