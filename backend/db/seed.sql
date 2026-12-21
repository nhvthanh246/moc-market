-- =============================================================================
-- Dữ liệu mẫu cho Mộc Market (giống MockData trong app Android)
-- Chạy SAU schema.sql và các file trong db/migrations/.
-- Mật khẩu của mọi tài khoản demo: 123456 (lưu dạng bcrypt hash)
-- =============================================================================
SET search_path TO ecommerce;

-- -----------------------------------------------------------------------------
-- Tài khoản
-- -----------------------------------------------------------------------------
INSERT INTO accounts (username, email, phone, password_hash, full_name, role) VALUES
 ('minhanh',    'minhanh@example.com', '0901234567', '$2b$10$iK5LJcfAmTc5sWK.R.gpGuQOC5tqmV5YDNIxFMKvlB6zogonbWIO.', 'Nguyễn Minh Anh', 'customer'),
 ('soundhouse', 'sound@example.com',   '0902000001', '$2b$10$iK5LJcfAmTc5sWK.R.gpGuQOC5tqmV5YDNIxFMKvlB6zogonbWIO.', 'Chủ shop Sound House', 'customer'),
 ('urbanstore', 'urban@example.com',   '0902000002', '$2b$10$iK5LJcfAmTc5sWK.R.gpGuQOC5tqmV5YDNIxFMKvlB6zogonbWIO.', 'Chủ shop Urban Store', 'customer'),
 ('nhaxinh',    'nhaxinh@example.com', '0902000003', '$2b$10$iK5LJcfAmTc5sWK.R.gpGuQOC5tqmV5YDNIxFMKvlB6zogonbWIO.', 'Chủ shop Nhà Xinh', 'customer'),
 ('purebeauty', 'beauty@example.com',  '0902000004', '$2b$10$iK5LJcfAmTc5sWK.R.gpGuQOC5tqmV5YDNIxFMKvlB6zogonbWIO.', 'Chủ shop Pure Beauty', 'customer'),
 ('lan',        'lan@example.com',     '0903000001', '$2b$10$iK5LJcfAmTc5sWK.R.gpGuQOC5tqmV5YDNIxFMKvlB6zogonbWIO.', 'Trần Thị Lan', 'customer'),
 ('admin',      'admin@example.com',   '0909000000', '$2b$10$iK5LJcfAmTc5sWK.R.gpGuQOC5tqmV5YDNIxFMKvlB6zogonbWIO.', 'Quản trị viên', 'admin');

INSERT INTO addresses (account_id, label, recipient_name, recipient_phone, address_line)
SELECT account_id, 'Nhà riêng', full_name, phone, '12 Nguyễn Trãi, Phường Bến Thành, Quận 1, TP.HCM'
  FROM accounts WHERE email = 'minhanh@example.com';
INSERT INTO addresses (account_id, label, recipient_name, recipient_phone, address_line)
SELECT account_id, 'Cơ quan', full_name, phone, '227 Nguyễn Văn Cừ, Quận 5, TP.HCM'
  FROM accounts WHERE email = 'minhanh@example.com';
INSERT INTO addresses (account_id, label, recipient_name, recipient_phone, address_line)
SELECT account_id, 'Nhà riêng', full_name, phone, '45 Lê Lợi, Quận Hải Châu, Đà Nẵng'
  FROM accounts WHERE email = 'lan@example.com';

-- -----------------------------------------------------------------------------
-- Gian hàng (minhanh vừa là khách hàng vừa là chủ shop Mộc Studio)
-- -----------------------------------------------------------------------------
INSERT INTO shops (owner_id, name, description, status)
SELECT a.account_id, s.name, s.description, 'active'
  FROM (VALUES
        (1, 'sound@example.com',   'Sound House', 'Thiết bị âm thanh và máy ảnh'),
        (2, 'minhanh@example.com', 'Mộc Studio',  'Thời trang tối giản, chất liệu tự nhiên'),
        (3, 'urban@example.com',   'Urban Store', 'Giày và phụ kiện đường phố'),
        (4, 'nhaxinh@example.com', 'Nhà Xinh',    'Đồ dùng trang trí nhà cửa'),
        (5, 'beauty@example.com',  'Pure Beauty', 'Mỹ phẩm chăm sóc da')
       ) AS s(ord, email, name, description)
  JOIN accounts a ON a.email = s.email
 ORDER BY s.ord;

-- -----------------------------------------------------------------------------
-- Danh mục (cây 2 cấp) và tỉ lệ hoa hồng
-- -----------------------------------------------------------------------------
INSERT INTO categories (parent_id, name, commission_rate) VALUES
 (NULL, 'Thời trang', 0.05),
 (NULL, 'Điện tử',    0.03),
 (NULL, 'Nhà cửa',    0.04),
 (NULL, 'Làm đẹp',    0.06);
INSERT INTO categories (parent_id, name, commission_rate)
SELECT category_id, c.name, c.rate
  FROM (VALUES ('Thời trang', 'Túi xách', 0.05),
               ('Thời trang', 'Giày dép', 0.04),
               ('Điện tử',    'Âm thanh', 0.03)) AS c(parent, name, rate)
  JOIN categories p ON p.name = c.parent AND p.parent_id IS NULL;

-- -----------------------------------------------------------------------------
-- Sản phẩm: mỗi sản phẩm 2 biến thể "Tiêu chuẩn" và "Cao cấp" (+100.000đ)
-- Tên biến thể lưu ở cột size (color để trống).
-- -----------------------------------------------------------------------------
CREATE TEMP TABLE seed_products (code text, name text, category text, shop text, image text, price bigint);
INSERT INTO seed_products VALUES
 ('P01', 'Tai nghe không dây Studio', 'Âm thanh',   'Sound House', 'product_headphones.jpg', 690000),
 ('P02', 'Túi tote Everyday',         'Túi xách',   'Mộc Studio',  'product_tote_bag.jpg',   189000),
 ('P03', 'Giày sneaker Urban',        'Giày dép',   'Urban Store', 'product_sneakers.jpg',   549000),
 ('P04', 'Đèn bàn Nordic',            'Nhà cửa',    'Nhà Xinh',    'product_desk_lamp.jpg',  329000),
 ('P05', 'Máy ảnh Mini Retro',        'Điện tử',    'Sound House', 'product_camera.jpg',    1290000),
 ('P06', 'Kem dưỡng Daily Care',      'Làm đẹp',    'Pure Beauty', 'product_cream.jpg',      259000),
 ('P07', 'Áo sơ mi Linen',            'Thời trang', 'Mộc Studio',  'product_linen_shirt.jpg',299000),
 ('P08', 'Bình giữ nhiệt Travel',     'Nhà cửa',    'Nhà Xinh',    'product_thermos.jpg',    219000);

INSERT INTO products (shop_id, category_id, name, description, image_url)
SELECT s.shop_id, c.category_id, sp.name,
       'Thiết kế tinh tế, chất liệu được chọn lọc dành cho cuộc sống mỗi ngày. Sản phẩm từ gian hàng '
         || sp.shop || '. Bảo hành 12 tháng, hỗ trợ đổi trả trong 7 ngày.',
       '/images/' || sp.image
  FROM seed_products sp
  JOIN shops s      ON s.name = sp.shop
  JOIN categories c ON c.name = sp.category
 ORDER BY sp.code;

INSERT INTO product_variants (product_id, sku, size, price, stock_quantity)
SELECT p.product_id, sp.code || v.suffix, v.label, sp.price + v.extra, v.stock
  FROM seed_products sp
  JOIN products p ON p.name = sp.name
 CROSS JOIN (VALUES ('-TC', 'Tiêu chuẩn', 0, 20),
                    ('-CC', 'Cao cấp', 100000, 8)) AS v(suffix, label, extra, stock)
 ORDER BY sp.code, v.suffix DESC;

DROP TABLE seed_products;

-- -----------------------------------------------------------------------------
-- Đơn vị vận chuyển và voucher
-- -----------------------------------------------------------------------------
INSERT INTO shipping_carriers (name) VALUES ('GHN'), ('GHTK'), ('Viettel Post');

-- Voucher của shop Mộc Studio: giảm 10%, tối đa 50.000đ, đơn từ 150.000đ
INSERT INTO vouchers (code, shop_id, discount_type, discount_value, max_discount,
                      min_order_value, start_at, end_at, usage_limit)
SELECT 'MOC10', shop_id, 'percent', 10, 50000, 150000,
       now() - interval '1 day', now() + interval '1 year', 100
  FROM shops WHERE name = 'Mộc Studio';

-- Voucher toàn sàn: giảm 20.000đ cho đơn từ 200.000đ
INSERT INTO vouchers (code, shop_id, discount_type, discount_value, max_discount,
                      min_order_value, start_at, end_at, usage_limit)
VALUES ('MOCMARKET20K', NULL, 'fixed', 20000, NULL, 200000,
        now() - interval '1 day', now() + interval '1 year', 500);

-- -----------------------------------------------------------------------------
-- Một lần mua đã hoàn thành (để báo cáo có số liệu): minhanh mua túi tote
-- của Mộc Studio và tai nghe của Sound House → tách 2 đơn, đi hết quy trình.
-- -----------------------------------------------------------------------------
DO $$
DECLARE
    v_customer bigint := (SELECT account_id FROM accounts WHERE email = 'minhanh@example.com');
    v_address  bigint := (SELECT address_id FROM addresses WHERE account_id = v_customer AND is_default);
    v_cart     bigint;
    v_order    record;
BEGIN
    INSERT INTO carts (account_id) VALUES (v_customer) RETURNING cart_id INTO v_cart;
    INSERT INTO cart_items (cart_id, variant_id, quantity)
    SELECT v_cart, variant_id, 1 FROM product_variants WHERE sku IN ('P02-TC', 'P01-TC');

    PERFORM checkout(v_customer, v_address, '{}'::jsonb,
                     (SELECT jsonb_object_agg(shop_id::text, 30000) FROM shops));

    FOR v_order IN SELECT * FROM orders WHERE customer_id = v_customer ORDER BY order_id LOOP
        INSERT INTO payments (order_id, method, amount) VALUES (v_order.order_id, 'cod', v_order.total_amount);
        UPDATE orders SET status = 'confirmed' WHERE order_id = v_order.order_id;
        INSERT INTO shipments (order_id, carrier_id, tracking_code)
        VALUES (v_order.order_id, (SELECT carrier_id FROM shipping_carriers WHERE name = 'GHN'),
                'GHN' || lpad(v_order.order_id::text, 8, '0'));
        UPDATE orders SET status = 'shipping'  WHERE order_id = v_order.order_id;
        UPDATE shipments SET delivered_at = now() WHERE order_id = v_order.order_id;
        UPDATE orders SET status = 'delivered' WHERE order_id = v_order.order_id;
        UPDATE payments SET status = 'succeeded', paid_at = now() WHERE order_id = v_order.order_id;
        UPDATE orders SET status = 'completed' WHERE order_id = v_order.order_id;
        UPDATE order_items SET rating = 5 WHERE order_id = v_order.order_id;
        INSERT INTO reviews (order_id, variant_id, comment)
        SELECT order_id, variant_id, 'Sản phẩm đúng mô tả, giao hàng nhanh.'
          FROM order_items WHERE order_id = v_order.order_id;
    END LOOP;
END $$;
