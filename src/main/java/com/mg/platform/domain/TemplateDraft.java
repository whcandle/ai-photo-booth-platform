package com.mg.platform.domain;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.mg.platform.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "template_drafts")
@Getter
@Setter
@JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
public class TemplateDraft extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "template_id", nullable = false)
    private Template template;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "base_version_id")
    private TemplateVersion baseVersion;

    @Column(name = "editor_type", nullable = false, length = 32)
    private String editorType;

    @Column(name = "schema_version", nullable = false, length = 32)
    private String schemaVersion;

    @Lob
    @Column(name = "editor_state_json", nullable = false, columnDefinition = "LONGTEXT")
    private String editorStateJson;

    @Column(nullable = false, length = 32)
    private String status = "DRAFT";
}
