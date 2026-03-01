package com.mg.platform.domain;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.mg.platform.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "template_builds")
@Getter
@Setter
@JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
public class TemplateBuild extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "draft_id", nullable = false)
    private TemplateDraft draft;

    @Column(name = "version_semver", nullable = false, length = 32)
    private String versionSemver;

    @Column(name = "output_zip_url", nullable = false, length = 512)
    private String outputZipUrl;

    @Column(name = "checksum_sha256", nullable = false, length = 64)
    private String checksumSha256;

    @Lob
    @Column(name = "build_log_json", columnDefinition = "LONGTEXT")
    private String buildLogJson;

    @Column(nullable = false, length = 32)
    private String status = "PENDING";
}
