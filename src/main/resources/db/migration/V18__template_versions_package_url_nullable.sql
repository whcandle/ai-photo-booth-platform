-- 允许创建版本时暂不填写 package_url（占位版本或仅 OSS key 后续补全）
ALTER TABLE template_versions
  MODIFY COLUMN package_url VARCHAR(512) NULL;
