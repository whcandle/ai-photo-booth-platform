package com.mg.platform.domain;

import com.mg.platform.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 模板 designerType 字典行，对应 {@code template_types}（见 Flyway V17）。
 */
@Entity
@Table(name = "template_types")
@Getter
@Setter
public class TemplateType extends BaseEntity {

    @Column(nullable = false, unique = true, length = 32)
    private String code;

    @Column(nullable = false, length = 128)
    private String name;

    @Column(length = 512)
    private String description;

    @Column(name = "strategy_key", length = 64)
    private String strategyKey;

    @Column(name = "designer_schema_key", length = 64)
    private String designerSchemaKey;

    @Column(nullable = false)
    private boolean enabled = true;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    @Column(name = "default_package_object_key", length = 255)
    private String defaultPackageObjectKey;

    @Column(name = "default_package_checksum", length = 64)
    private String defaultPackageChecksum;
}
