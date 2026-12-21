-- Bật/tắt voucher mà không phải sửa ngày hiệu lực.
-- Chạy lại nhiều lần vẫn an toàn (IF NOT EXISTS / OR REPLACE).
SET search_path TO ecommerce;

ALTER TABLE vouchers ADD COLUMN IF NOT EXISTS is_active boolean NOT NULL DEFAULT true;

-- Không cho gắn voucher đã tắt vào đơn (hàm checkout gắn voucher bằng UPDATE orders SET voucher_id).
CREATE OR REPLACE FUNCTION orders_check_voucher_active() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.voucher_id IS NOT NULL AND EXISTS (
        SELECT 1 FROM vouchers WHERE voucher_id = NEW.voucher_id AND NOT is_active
    ) THEN
        RAISE EXCEPTION 'Voucher đã ngừng áp dụng';
    END IF;
    RETURN NEW;
END $$;

DROP TRIGGER IF EXISTS orders_voucher_active_biu ON orders;
CREATE TRIGGER orders_voucher_active_biu
    BEFORE INSERT OR UPDATE OF voucher_id ON orders
    FOR EACH ROW EXECUTE FUNCTION orders_check_voucher_active();
