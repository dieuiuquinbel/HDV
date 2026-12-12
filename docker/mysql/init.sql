CREATE DATABASE IF NOT EXISTS user_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS court_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS booking_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS payment_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS notification_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- Cap quyen cho tai khoan sport_user (mat khau lay theo MYSQL_PASSWORD tu .env, khong ghi de cung)
GRANT ALL PRIVILEGES ON user_db.* TO 'sport_user'@'%';
GRANT ALL PRIVILEGES ON court_db.* TO 'sport_user'@'%';
GRANT ALL PRIVILEGES ON booking_db.* TO 'sport_user'@'%';
GRANT ALL PRIVILEGES ON payment_db.* TO 'sport_user'@'%';
GRANT ALL PRIVILEGES ON notification_db.* TO 'sport_user'@'%';
FLUSH PRIVILEGES;
