\set ON_ERROR_STOP on
SET search_path TO ecommerce;

CREATE FUNCTION pg_temp.expect_error(p_sql text, p_label text) RETURNS void LANGUAGE plpgsql AS $$
BEGIN
    BEGIN
        EXECUTE p_sql;
    EXCEPTION WHEN OTHERS THEN
        RAISE NOTICE 'OK (bị chặn) %: %', p_label, SQLERRM;
        RETURN;
    END;
    RAISE EXCEPTION 'FAIL: % lẽ ra phải lỗi', p_label;
END $$;

-- B1: tài khoản, địa chỉ
INSERT INTO accounts (username, email, phone, password_hash, full_name, role) VALUES
 ('chi_a',  'a@example.com',     '0901000001', 'x', 'Chị A', 'customer'),
 ('shop_a', 'shopa@example.com', '0901000002', 'x', 'Chủ shop A', 'customer'),
 ('shop_b', 'shopb@example.com', '0901000003', 'x', 'Chủ shop B', 'customer'),
 ('admin',  'admin@example.com', '0901000004', 'x', 'Admin', 'admin');
CREATE FUNCTION pg_temp.oa() RETURNS bigint LANGUAGE sql AS $$ SELECT order_id FROM ecommerce.orders WHERE shop_id = 1 $$;
CREATE FUNCTION pg_temp.ob() RETURNS bigint LANGUAGE sql AS $$ SELECT order_id FROM ecommerce.orders WHERE shop_id = 2 $$;
SELECT pg_temp.expect_error($$INSERT INTO accounts (username,email,phone,password_hash) VALUES ('x','A@example.com','0909999999','x')$$, 'email trùng');

INSERT INTO addresses (account_id, label, recipient_name, recipient_phone, address_line)
VALUES (1, 'Nhà riêng', 'Chị A', '0901000001', '1 Lê Lợi, Q1'),
       (1, 'Cơ quan',   'Chị A', '0901000001', '2 Nguyễn Huệ, Q1');
DO $$ BEGIN
  ASSERT (SELECT label FROM addresses WHERE is_default AND account_id=1) = 'Nhà riêng', 'địa chỉ đầu tiên phải mặc định';
END $$;
UPDATE addresses SET is_default = true WHERE address_id = 2;
DO $$ BEGIN
  ASSERT (SELECT count(*) FROM addresses WHERE is_default AND account_id=1) = 1, 'chỉ 1 mặc định';
  ASSERT (SELECT address_id FROM addresses WHERE is_default AND account_id=1) = 2;
END $$;
UPDATE addresses SET is_default = true WHERE address_id = 1;
SELECT pg_temp.expect_error($$UPDATE addresses SET is_default=false WHERE address_id=1$$, 'bỏ mặc định duy nhất');

INSERT INTO shops (owner_id, name, status) VALUES (2, 'Shop A', 'active'), (3, 'Shop B', 'active');
SELECT pg_temp.expect_error($$INSERT INTO shops (owner_id, name) VALUES (2, 'Shop A2')$$, 'một tài khoản hai shop');

INSERT INTO categories (parent_id, name, commission_rate) VALUES (NULL, 'Thời trang', 0.05);
INSERT INTO categories (parent_id, name, commission_rate) VALUES (1, 'Áo nữ', 0.06), (1, 'Giày dép', 0.04);
SELECT pg_temp.expect_error($$UPDATE categories SET parent_id = 2 WHERE category_id = 1$$, 'vòng lặp danh mục');
SELECT pg_temp.expect_error($$INSERT INTO categories (parent_id, name) VALUES (NULL, 'Thời trang')$$, 'trùng tên danh mục gốc');

-- Sản phẩm phải có biến thể
SELECT pg_temp.expect_error($$INSERT INTO products (shop_id, category_id, name) VALUES (1, 2, 'Không biến thể'); SET CONSTRAINTS ALL IMMEDIATE$$, 'sản phẩm không có biến thể');

BEGIN;
INSERT INTO products (shop_id, category_id, name) VALUES (1, 2, 'Áo sơ mi');
INSERT INTO product_variants (product_id, sku, color, size, price, stock_quantity) VALUES
 (currval(pg_get_serial_sequence('products','product_id')), 'AO-TRANG-M', 'Trắng', 'M', 300000, 2),
 (currval(pg_get_serial_sequence('products','product_id')), 'AO-TRANG-L', 'Trắng', 'L', 300000, 5);
INSERT INTO products (shop_id, category_id, name) VALUES (2, 3, 'Giày');
INSERT INTO product_variants (product_id, sku, size, price, stock_quantity) VALUES
 (currval(pg_get_serial_sequence('products','product_id')), 'GIAY-37', '37', 500000, 3);
COMMIT;
SELECT pg_temp.expect_error($$INSERT INTO product_variants (product_id, sku, price) VALUES (1, 'X', 0)$$, 'giá = 0');

INSERT INTO vouchers (code, shop_id, discount_type, discount_value, max_discount, min_order_value, start_at, end_at, usage_limit)
VALUES ('SHOPA10', 1, 'percent', 10, 50000, 100000, now() - interval '1 day', now() + interval '1 day', 1),
       ('SHOPB50', 2, 'fixed', 50000, NULL, 0, now() - interval '1 day', now() + interval '1 day', 5);
INSERT INTO shipping_carriers (name) VALUES ('GHN'), ('GHTK');

-- B2: giỏ hàng
INSERT INTO carts (account_id) VALUES (1);
INSERT INTO cart_items (cart_id, variant_id, quantity) VALUES (1, 1, 3), (1, 3, 1);
SELECT pg_temp.expect_error($$INSERT INTO cart_items (cart_id, variant_id, quantity) VALUES (1, 1, 1)$$, 'trùng biến thể trong giỏ');

-- Bán vượt kho (áo M chỉ còn 2) → rollback toàn bộ
SELECT pg_temp.expect_error($$SELECT * FROM checkout(1, 1)$$, 'bán vượt tồn kho');
DO $$ BEGIN
  ASSERT (SELECT count(*) FROM orders) = 0, 'không được tạo đơn dở dang';
  ASSERT (SELECT stock_quantity FROM product_variants WHERE variant_id = 1) = 2;
END $$;
-- Voucher shop B dùng cho shop A
UPDATE cart_items SET quantity = 1 WHERE variant_id = 1;
SELECT pg_temp.expect_error($$SELECT * FROM checkout(1, 1, '{"1":"SHOPB50"}')$$, 'voucher sai shop');

-- B3: đặt hàng, tách 2 đơn, voucher shop A
SELECT * FROM checkout(1, 1, '{"1":"SHOPA10"}', '{"1":30000,"2":20000}');
SELECT order_id, shop_id, subtotal, shipping_fee, discount_amount, total_amount, status, shipping_address FROM orders ORDER BY order_id;
DO $$ BEGIN
  ASSERT (SELECT count(*) FROM orders) = 2, 'phải tách 2 đơn';
  ASSERT (SELECT total_amount FROM orders WHERE order_id = pg_temp.oa()) = 300000 + 30000 - 30000;
  ASSERT (SELECT stock_quantity FROM product_variants WHERE variant_id = 1) = 1;
  ASSERT (SELECT used_count FROM vouchers WHERE code = 'SHOPA10') = 1;
  ASSERT (SELECT count(*) FROM cart_items) = 0, 'giỏ phải trống';
END $$;

-- Đổi giá sau khi đặt không ảnh hưởng đơn cũ
UPDATE product_variants SET price = 999000 WHERE variant_id = 1;
UPDATE addresses SET address_line = 'Địa chỉ mới' WHERE address_id = 1;
DO $$ BEGIN
  ASSERT (SELECT unit_price FROM order_items WHERE order_id = pg_temp.oa()) = 300000;
  ASSERT (SELECT shipping_address FROM orders WHERE order_id = pg_temp.oa()) = '1 Lê Lợi, Q1';
END $$;

-- Biến thể shop B không được vào đơn shop A
SELECT pg_temp.expect_error($$INSERT INTO order_items (order_id, variant_id, product_name, variant_label, unit_price, quantity, commission_rate) VALUES (pg_temp.oa(), 3, 'x', 'x', 1, 1, 0)$$, 'biến thể sai shop');

-- B4: thanh toán (ví thất bại rồi thành công; COD)
INSERT INTO payments (order_id, method, status, amount) VALUES (pg_temp.oa(), 'e_wallet', 'failed', 300000);
INSERT INTO payments (order_id, method, status, amount, paid_at) VALUES (pg_temp.oa(), 'e_wallet', 'succeeded', 300000, now());
SELECT pg_temp.expect_error($$INSERT INTO payments (order_id, method, status, amount, paid_at) VALUES (pg_temp.oa(), 'card', 'succeeded', 300000, now())$$, 'hai lần thanh toán thành công');
SELECT pg_temp.expect_error($$INSERT INTO payments (order_id, method, status, amount, paid_at) VALUES (pg_temp.ob(), 'card', 'succeeded', 1, now())$$, 'sai số tiền');
INSERT INTO payments (order_id, method, amount) VALUES (pg_temp.ob(), 'cod', 520000);

-- B5–B6: trạng thái
SELECT pg_temp.expect_error($$UPDATE orders SET status = 'completed' WHERE order_id = pg_temp.oa()$$, 'nhảy cóc trạng thái');
UPDATE orders SET status = 'confirmed' WHERE order_id = pg_temp.oa();
SELECT pg_temp.expect_error($$UPDATE orders SET status = 'shipping' WHERE order_id = pg_temp.oa()$$, 'giao khi chưa có vận đơn');
INSERT INTO shipments (order_id, carrier_id, tracking_code) VALUES (pg_temp.oa(), 1, 'GHN123');
SELECT pg_temp.expect_error($$INSERT INTO shipments (order_id, carrier_id, tracking_code) VALUES (pg_temp.oa(), 2, 'GHTK1')$$, 'hai vận đơn');
UPDATE orders SET status = 'shipping'  WHERE order_id = pg_temp.oa();
SELECT pg_temp.expect_error($$UPDATE orders SET status = 'cancelled', cancel_reason='x' WHERE order_id = pg_temp.oa()$$, 'hủy khi đang giao');
UPDATE orders SET status = 'delivered' WHERE order_id = pg_temp.oa();
UPDATE orders SET status = 'completed' WHERE order_id = pg_temp.oa();

-- Hủy đơn shop B: hoàn kho, hoàn lượt voucher, payment pending → failed
UPDATE orders SET status = 'cancelled', cancel_reason = 'Đổi ý' WHERE order_id = pg_temp.ob();
DO $$ BEGIN
  ASSERT (SELECT stock_quantity FROM product_variants WHERE variant_id = 3) = 3, 'phải hoàn kho';
  ASSERT (SELECT status FROM payments WHERE order_id = pg_temp.ob()) = 'failed';
END $$;
SELECT pg_temp.expect_error($$UPDATE orders SET status = 'pending' WHERE order_id = pg_temp.ob()$$, 'mở lại đơn đã hủy');

-- B7: đánh giá
SELECT pg_temp.expect_error($$UPDATE order_items SET rating = 5 WHERE order_id = pg_temp.ob()$$, 'chấm sao đơn chưa hoàn thành');
UPDATE order_items SET rating = 5 WHERE order_id = pg_temp.oa();
SELECT pg_temp.expect_error($$UPDATE order_items SET rating = 4 WHERE order_id = pg_temp.oa()$$, 'chấm sao lần 2');
INSERT INTO reviews (order_id, variant_id, comment) VALUES (pg_temp.oa(), 1, 'Áo đẹp'), (pg_temp.oa(), 1, 'Mặc 1 tháng vẫn tốt');

-- B8: báo cáo
SELECT * FROM product_rating_stats ORDER BY product_id;
SELECT * FROM shop_rating_stats ORDER BY shop_id;
SELECT * FROM shop_monthly_revenue;
SELECT * FROM category_monthly_revenue;
SELECT * FROM shop_cancellation_rate ORDER BY shop_id;
SELECT * FROM low_stock_variants;

-- Xóa địa chỉ mặc định → địa chỉ còn lại thành mặc định
DELETE FROM addresses WHERE address_id = 1;
DO $$ BEGIN
  ASSERT (SELECT is_default FROM addresses WHERE address_id = 2);
END $$;

\echo ALL TESTS PASSED
