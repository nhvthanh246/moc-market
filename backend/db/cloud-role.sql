-- Tạo tài khoản database riêng cho backend khi chạy trên cloud (Supabase/Neon).
-- Chạy SAU khi đã tạo schema ecommerce (docs/database/01..05_*.sql + db/seed.sql), bằng tài khoản quản trị của database.
-- Thay :'api_password' bằng mật khẩu mạnh (psql: \set api_password '...'); KHÔNG commit mật khẩu.
SET search_path TO ecommerce;

DO $$ BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'moc_api') THEN
        CREATE ROLE moc_api LOGIN;
    END IF;
END $$;
ALTER ROLE moc_api WITH LOGIN PASSWORD :'api_password';

-- Chỉ được dùng schema ecommerce.
GRANT USAGE ON SCHEMA ecommerce TO moc_api;
GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA ecommerce TO moc_api;
GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA ecommerce TO moc_api;
GRANT EXECUTE ON ALL FUNCTIONS IN SCHEMA ecommerce TO moc_api;

-- Pooler trên cloud có thể không nhận tham số search_path/TimeZone khi kết nối: đặt sẵn cho tài khoản.
-- (Backend lưu và đọc các cột TIMESTAMP theo giờ UTC.)
ALTER ROLE moc_api SET search_path = ecommerce, public;
ALTER ROLE moc_api SET TimeZone = 'UTC';
