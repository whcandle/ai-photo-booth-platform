-- 1️⃣ 创建新表（不会删除数据）
CREATE TABLE IF NOT EXISTS sys_member_package (
                                                  package_id BIGINT NOT NULL AUTO_INCREMENT,
                                                  code VARCHAR(64) NOT NULL,
    name VARCHAR(100) NOT NULL,
    duration INT NOT NULL,
    billing_period VARCHAR(16) NOT NULL DEFAULT 'YEAR',
    amount DECIMAL(10,2) NOT NULL,
    price_currency VARCHAR(8) NOT NULL DEFAULT 'CNY',
    points INT NOT NULL,
    status VARCHAR(20) DEFAULT 'active',
    description VARCHAR(500) DEFAULT NULL,
    create_time DATETIME DEFAULT NULL,
    update_time DATETIME DEFAULT NULL,
    PRIMARY KEY(package_id),
    UNIQUE KEY uk_sys_member_package_code(code)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 2️⃣ 注释掉旧表数据迁移
-- INSERT INTO sys_member_package (...) SELECT ... FROM membership_plans;

-- 3️⃣ 添加外键（确保列类型匹配）
ALTER TABLE merchant_subscriptions
    ADD CONSTRAINT fk_subs_plan
        FOREIGN KEY (plan_id) REFERENCES sys_member_package(package_id)
            ON DELETE CASCADE
            ON UPDATE CASCADE;