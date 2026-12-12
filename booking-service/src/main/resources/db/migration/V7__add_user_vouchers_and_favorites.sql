-- V7__add_user_vouchers_and_favorites.sql
-- Bang luu kho voucher ca nhan (ma da luu & lich su doi diem) va san yeu thich dong bo da thiet bi
CREATE TABLE IF NOT EXISTS user_vouchers (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    voucher_code VARCHAR(50) NOT NULL,
    source VARCHAR(20) NOT NULL DEFAULT 'SAVED',
    points_spent INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_uv_user (user_id),
    INDEX idx_uv_user_code (user_id, voucher_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS user_favorites (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    court_code VARCHAR(50) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_uf_user_court (user_id, court_code),
    INDEX idx_uf_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
