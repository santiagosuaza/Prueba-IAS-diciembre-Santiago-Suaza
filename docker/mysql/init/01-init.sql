-- Se ejecuta solo la PRIMERA vez que se crea el volumen (docker compose down -v para repetir).
-- El esquema de la aplicación lo gestiona Flyway; aquí solo se prepara la BD de pruebas.
CREATE DATABASE IF NOT EXISTS app_test CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
GRANT ALL PRIVILEGES ON app_test.* TO 'app'@'%';
FLUSH PRIVILEGES;
