package com.mg.platform.common.dto;

import lombok.Data;

import java.util.List;
import java.util.Map;

@Data
public class AiResolveRequest {
    private String capability;
    private String templateCode;
    private String versionSemver;
    private String merchantCode;
    /** 设备编码（可选），用于商户策略灰度按设备放量 */
    private String deviceCode;
    private List<String> prefer;
    private Constraints constraints;
    private Map<String, Object> hintParams;

    @Data
    public static class Constraints {
        private Integer timeoutMs;
        private Integer maxCostTier;
    }
}
