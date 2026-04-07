package com.mg.platform.common.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class TemplatePackageKeyUtilTest {

    @Test
    void extractPathFromHttpUrl_ossStyle() {
        assertEquals(
                "templates/tpl/1/pkg.zip",
                TemplatePackageKeyUtil.extractPathFromHttpUrl(
                        "https://oss.example.com/templates/tpl/1/pkg.zip"));
    }

    @Test
    void extractPathFromHttpUrl_nonHttpReturnsNull() {
        assertNull(TemplatePackageKeyUtil.extractPathFromHttpUrl("templates/a/b.zip"));
        assertNull(TemplatePackageKeyUtil.extractPathFromHttpUrl(null));
        assertNull(TemplatePackageKeyUtil.extractPathFromHttpUrl(""));
    }

    @Test
    void extractPathFromHttpUrl_invalidUrlReturnsNull() {
        assertNull(TemplatePackageKeyUtil.extractPathFromHttpUrl("https://[invalid"));
    }
}
