-- Flyway: V17__template_type.sql
-- 模板类型字典：与 templates.designer_type（字符串 code）逻辑对齐；不改 templates 表结构。
-- strategy_key 对应 TemplateTypeRegistry 已注册键（Java 策略 Bean），非表内实现。
-- GENERIC_V1 无 Designer 策略：strategy_key 为 NULL。

SET NAMES utf8mb4;
SET time_zone = '+00:00';

CREATE TABLE template_types (
  id                    BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  code                  VARCHAR(32)  NOT NULL,
  name                  VARCHAR(128) NOT NULL,
  description           VARCHAR(512) NULL,
  strategy_key          VARCHAR(64)  NULL COMMENT 'Registry 注册键，如 ID_PHOTO_V1；无策略则为 NULL',
  designer_schema_key   VARCHAR(64)  NULL COMMENT '可选：前端表单/JSON Schema 版本占位',
  enabled               TINYINT(1)   NOT NULL DEFAULT 1,
  sort_order            INT          NOT NULL DEFAULT 0,
  created_at            TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at            TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted_at            TIMESTAMP    NULL COMMENT '软删；非空表示逻辑删除',
  PRIMARY KEY (id),
  UNIQUE KEY uk_template_types_code (code),
  KEY idx_template_types_enabled_sort (enabled, sort_order),
  KEY idx_template_types_deleted_at (deleted_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COMMENT='模板 designerType 字典；code 与 templates.designer_type 一致';

-- 种子数据：与 AdminService.ALLOWED_DESIGNER_TYPES + DesignerTemplateTypeConfiguration 对齐
-- NEW_DESIGNER_TYPE 与 STYLE_PORTRAIT_V1 共用同一 Java 策略，strategy_key 均为 STYLE_PORTRAIT_V1

INSERT INTO template_types
  (code, name, description, strategy_key, designer_schema_key, enabled, sort_order, deleted_at)
VALUES
  (
    'GENERIC_V1',
    '通用 V1',
    '默认类型；创建时缺省 designerType 落此；不参与 Designer 运行时/导出策略',
    NULL,
    NULL,
    1,
    10,
    NULL
  ),
  (
    'ID_PHOTO_V1',
    '证件照 V1',
    '抠图合成管线（C_CUTOUT_COMPOSE）；Designer 策略 IdPhotoTemplateTypeStrategy',
    'ID_PHOTO_V1',
    'id_photo_v1',
    1,
    20,
    NULL
  ),
  (
    'STYLE_PORTRAIT_V1',
    '风格肖像 V1',
    '图生图管线（B_IMG2IMG）；Designer 策略 StylePortraitTemplateTypeStrategy',
    'STYLE_PORTRAIT_V1',
    'style_portrait_v1',
    1,
    30,
    NULL
  ),
  (
    'NEW_DESIGNER_TYPE',
    '新设计器类型（占位）',
    '与 STYLE_PORTRAIT_V1 共用同一套运行时/导出策略；独立 code 便于运营区分',
    'STYLE_PORTRAIT_V1',
    'style_portrait_v1',
    1,
    40,
    NULL
  );
