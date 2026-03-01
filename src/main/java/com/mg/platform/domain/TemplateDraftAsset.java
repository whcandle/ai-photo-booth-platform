package com.mg.platform.domain;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.mg.platform.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "template_draft_assets")
@Getter
@Setter
@JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
public class TemplateDraftAsset extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "draft_id", nullable = false)
    private TemplateDraft draft;

    @Column(name = "storage_url", nullable = false, length = 512)
    private String storageUrl;

    @Column(nullable = false, length = 64)
    private String sha256;

    @Column(name = "meta_json", columnDefinition = "JSON")
    private String metaJson;
}
