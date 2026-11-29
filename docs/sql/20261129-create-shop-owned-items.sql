-- 상점 API 배포 전에 운영 DB에 적용합니다.
CREATE TABLE IF NOT EXISTS injecapstone.shop_owned_items (
                                                             id BIGINT NOT NULL AUTO_INCREMENT,
                                                             user_id BIGINT NOT NULL,
                                                             item_code VARCHAR(40) NOT NULL,
    equipped_slot VARCHAR(16) DEFAULT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_shop_owned_user_item (user_id, item_code),
    UNIQUE KEY uk_shop_owned_user_slot (user_id, equipped_slot),
    CONSTRAINT fk_shop_owned_user
    FOREIGN KEY (user_id) REFERENCES injecapstone.users (id) ON DELETE CASCADE
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;