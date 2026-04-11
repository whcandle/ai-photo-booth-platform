package com.mg.platform.domain;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.mg.platform.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "template_versions")
@Getter
@Setter
@JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
public class TemplateVersion extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "template_id", nullable = false)
    private Template template;

    @Column(nullable = false, length = 32)
    private String version;

    /**
     * 数据库列 {@code package_url} <b>永久保留</b>：存持久化或预签名 http(s) 地址，供<strong>老客户端</strong>直连下载与<strong>运维/控制台</strong>对照查看。
     * <p>业务与设备 API 的权威定位仍以 {@link #packageObjectKey} 为准；设备侧在同时存在 URL 与 key 时优先返回本字段对应地址（老 URL 可继续访问）。
     * 若仅有 URL、{@link #packageObjectKey} 为空，可用管理端补全任务写入 key，<b>不删除</b>本列。</p>
     */
    @Column(name = "package_url", length = 512)
    private String packageUrl;

    /** OSS 对象键（业务权威）；预签名与补全逻辑依赖此字段。 */
    @Column(name = "package_object_key", length = 512)
    private String packageObjectKey;

    @Column(length = 128)
    private String checksum;

    @Column(name = "manifest_json", columnDefinition = "JSON")
    private String manifestJson;

    @Column(nullable = false, length = 32)
    private String status = "ACTIVE"; // ACTIVE/ROLLBACK

    /**
     * 仅 API 序列化：创建版本时是否走了「模板类型默认基线包」克隆分支（不落库）。
     */
    @Transient
    @JsonProperty("usedDefaultBaselinePackage")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Boolean usedDefaultBaselinePackage;
}
