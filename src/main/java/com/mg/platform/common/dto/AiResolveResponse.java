package com.mg.platform.common.dto;

import lombok.Data;

import java.util.List;
import java.util.Map;

@Data
public class AiResolveResponse {
    private String mode;
    private String capability;
    private Direct direct;

    @Data
    public static class Direct {
        private String providerCode;
        private String endpoint;
        private Auth auth;
        private Integer timeoutMs;
        private Map<String, Object> params;
        private InputConstraints constraints;
    }

    @Data
    public static class Auth {
        private String type;
        private String apiKey;
    }

    @Data
    public static class InputConstraints {
        private Long maxBytes;
        private Integer maxSide;
        private Long maxPixels;
        private List<String> acceptFormats;
        private Integer defaultQuality;
    }
}
