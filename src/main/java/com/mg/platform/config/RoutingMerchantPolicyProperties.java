package com.mg.platform.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * MERCHANT 层路由策略（DB policy）的灰度与回退开关。
 * <p>
 * 仅影响 resolve 链路中「request.prefer 为空时」的商户策略层；模板 rules 里的 prefer、GLOBAL policy、priority 不变。
 */
@Data
@ConfigurationProperties(prefix = "platform.routing.merchant-policy")
public class RoutingMerchantPolicyProperties {

    /**
     * 全局回退：为 true 时永不读取 MERCHANT scope 策略（等价于全量关闭商户策略层）。
     */
    private boolean rollbackAll = false;

    /**
     * 按能力回退：列出的 capability 不读 MERCHANT 策略（例如 img2img 单独回退）。
     */
    private List<String> rollbackCapabilities = new ArrayList<>();

    /**
     * 按商户回退：列出的 merchantCode（trim 后精确匹配）不读 MERCHANT 策略。
     */
    private List<String> rollbackMerchantCodes = new ArrayList<>();

    private Grayscale grayscale = new Grayscale();

    @Data
    public static class Grayscale {
        /**
         * off：不限制（在未被 rollback 时，照常走商户策略）<br>
         * allowlist：仅白名单商户或设备走商户策略<br>
         * percentage：按 merchantCode|deviceCode 稳定哈希取模，小流量百分比命中商户策略
         */
        private String mode = "off";

        private List<String> merchantCodes = new ArrayList<>();
        private List<String> deviceCodes = new ArrayList<>();

        /** 0–100，percentage 模式使用 */
        private int percentage = 0;
    }
}
