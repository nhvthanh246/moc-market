-- =============================================================================
-- Dữ liệu mẫu cho Mộc Market (database "Chỉnh sửa v1")
-- Chạy SAU docs/database/01_schema.sql … 05_indexes.sql (trong schema ecommerce).
-- Mật khẩu của mọi tài khoản demo: 123456 (lưu dạng bcrypt hash)
--
-- Đơn hàng mẫu KHÔNG chèn thẳng vào orders/order_items: tạo qua fn_add_to_cart +
-- fn_place_order rồi UPDATE chuyển trạng thái đúng trình tự (trigger chặn nếu làm khác).
-- =============================================================================
SET search_path TO ecommerce;
SET client_encoding = 'UTF8';
SET TimeZone = 'UTC'; -- backend lưu/đọc cột TIMESTAMP theo giờ UTC

-- -----------------------------------------------------------------------------
-- Tài khoản (trigger trg_account_create_cart tự tạo giỏ hàng 1-1 cho mỗi tài khoản)
-- -----------------------------------------------------------------------------
INSERT INTO accounts (username, full_name, password_hash, email, phone_number, role) VALUES
 ('minhanh',    'Nguyễn Minh Anh',      '$2b$10$iK5LJcfAmTc5sWK.R.gpGuQOC5tqmV5YDNIxFMKvlB6zogonbWIO.', 'minhanh@example.com', '0901234567', 'customer'),
 ('soundhouse', 'Chủ shop Sound House', '$2b$10$iK5LJcfAmTc5sWK.R.gpGuQOC5tqmV5YDNIxFMKvlB6zogonbWIO.', 'sound@example.com',   '0902000001', 'customer'),
 ('urbanstore', 'Chủ shop Urban Store', '$2b$10$iK5LJcfAmTc5sWK.R.gpGuQOC5tqmV5YDNIxFMKvlB6zogonbWIO.', 'urban@example.com',   '0902000002', 'customer'),
 ('nhaxinh',    'Chủ shop Nhà Xinh',    '$2b$10$iK5LJcfAmTc5sWK.R.gpGuQOC5tqmV5YDNIxFMKvlB6zogonbWIO.', 'nhaxinh@example.com', '0902000003', 'customer'),
 ('purebeauty', 'Chủ shop Pure Beauty', '$2b$10$iK5LJcfAmTc5sWK.R.gpGuQOC5tqmV5YDNIxFMKvlB6zogonbWIO.', 'beauty@example.com',  '0902000004', 'customer'),
 ('lan',        'Trần Thị Lan',         '$2b$10$iK5LJcfAmTc5sWK.R.gpGuQOC5tqmV5YDNIxFMKvlB6zogonbWIO.', 'lan@example.com',     '0903000001', 'customer'),
 ('admin',      'Quản trị viên',        '$2b$10$iK5LJcfAmTc5sWK.R.gpGuQOC5tqmV5YDNIxFMKvlB6zogonbWIO.', 'admin@example.com',   '0909000000', 'admin');

-- Địa chỉ của minhanh: địa chỉ đầu tiên tự thành mặc định (trigger trg_address_single_default)
INSERT INTO addresses (account_id, address_name)
SELECT account_id, '227 Nguyễn Văn Cừ, Quận 5, TP.HCM'
  FROM accounts WHERE email = 'minhanh@example.com';
INSERT INTO addresses (account_id, address_name)
SELECT account_id, '12 Nguyễn Trãi, Phường Bến Thành, Quận 1, TP.HCM'
  FROM accounts WHERE email = 'minhanh@example.com';

-- -----------------------------------------------------------------------------
-- Gian hàng (minhanh vừa là khách hàng vừa là chủ shop Mộc Studio), đều đang hoạt động
-- -----------------------------------------------------------------------------
INSERT INTO shops (shop_name, owner_id, status)
SELECT s.shop_name, a.account_id, 'active'
  FROM (VALUES
        (1, 'sound@example.com',   'Sound House'),
        (2, 'minhanh@example.com', 'Mộc Studio'),
        (3, 'urban@example.com',   'Urban Store'),
        (4, 'nhaxinh@example.com', 'Nhà Xinh'),
        (5, 'beauty@example.com',  'Pure Beauty')
       ) AS s(ord, email, shop_name)
  JOIN accounts a ON a.email = s.email
 ORDER BY s.ord;

-- -----------------------------------------------------------------------------
-- Danh mục (cây 2 cấp) và tỉ lệ hoa hồng
-- -----------------------------------------------------------------------------
INSERT INTO categories (parent_category_id, category_name, commission_rate) VALUES
 (NULL, 'Thời trang', 0.05),
 (NULL, 'Điện tử',    0.03),
 (NULL, 'Nhà cửa',    0.04),
 (NULL, 'Làm đẹp',    0.06);
INSERT INTO categories (parent_category_id, category_name, commission_rate)
SELECT p.category_id, c.name, c.rate
  FROM (VALUES (1, 'Thời trang', 'Túi xách', 0.05),
               (2, 'Thời trang', 'Giày dép', 0.04),
               (3, 'Điện tử',    'Âm thanh', 0.03)) AS c(ord, parent, name, rate)
  JOIN categories p ON p.category_name = c.parent AND p.parent_category_id IS NULL
 ORDER BY c.ord;

-- -----------------------------------------------------------------------------
-- Sản phẩm: mỗi sản phẩm 2 biến thể (type) "Tiêu chuẩn" (tồn 20) và "Cao cấp" (+100.000đ, tồn 8).
-- SKU P01-TC / P01-CC…; ảnh theo biến thể (ảnh có sẵn trong backend/public/images).
-- Sản phẩm và biến thể đầu tiên phải được tạo cùng transaction (trigger 3 không cho sản phẩm 0 biến thể khi xóa).
-- -----------------------------------------------------------------------------
CREATE TEMP TABLE seed_products (code text, name text, category text, shop text, image text, price numeric);
INSERT INTO seed_products VALUES
 ('P01', 'Tai nghe không dây Studio', 'Âm thanh',   'Sound House', 'product_headphones',  690000),
 ('P02', 'Túi tote Everyday',         'Túi xách',   'Mộc Studio',  'product_tote_bag',    189000),
 ('P03', 'Giày sneaker Urban',        'Giày dép',   'Urban Store', 'product_sneakers',    549000),
 ('P04', 'Đèn bàn Nordic',            'Nhà cửa',    'Nhà Xinh',    'product_desk_lamp',   329000),
 ('P05', 'Máy ảnh Mini Retro',        'Điện tử',    'Sound House', 'product_camera',     1290000),
 ('P06', 'Kem dưỡng Daily Care',      'Làm đẹp',    'Pure Beauty', 'product_cream',       259000),
 ('P07', 'Áo sơ mi Linen',            'Thời trang', 'Mộc Studio',  'product_linen_shirt', 299000),
 ('P08', 'Bình giữ nhiệt Travel',     'Nhà cửa',    'Nhà Xinh',    'product_thermos',     219000);

INSERT INTO products (shop_id, category_id, product_name, description)
SELECT s.shop_id, c.category_id, sp.name,
       'Thiết kế tinh tế, chất liệu được chọn lọc dành cho cuộc sống mỗi ngày. Sản phẩm từ gian hàng '
         || sp.shop || '. Bảo hành 12 tháng, hỗ trợ đổi trả trong 7 ngày.'
  FROM seed_products sp
  JOIN shops s      ON s.shop_name = sp.shop
  JOIN categories c ON c.category_name = sp.category
 ORDER BY sp.code;

INSERT INTO variants (product_id, sku, type, unit_price, stock_quantity, image_url)
SELECT p.product_id, sp.code || v.suffix, v.label, sp.price + v.extra, v.stock,
       '/images/' || sp.image || v.image_suffix || '.jpg'
  FROM seed_products sp
  JOIN products p ON p.product_name = sp.name
 CROSS JOIN (VALUES (1, '-TC', 'Tiêu chuẩn', 0,      20, ''),
                    (2, '-CC', 'Cao cấp',    100000, 8,  '_premium')) AS v(ord, suffix, label, extra, stock, image_suffix)
 ORDER BY sp.code, v.ord;

DROP TABLE seed_products;

-- -----------------------------------------------------------------------------
-- Đơn vị vận chuyển và voucher (voucher chỉ giảm số tiền cố định)
-- -----------------------------------------------------------------------------
INSERT INTO shipments (shipment_name) VALUES ('GHN'), ('GHTK'), ('Viettel Post');

-- Voucher của shop Mộc Studio: giảm 10.000đ cho đơn từ 150.000đ
INSERT INTO vouchers (code, shop_id, start_time, end_time, minimum_order_value, usage_limit, discount_value)
SELECT 'MOC10', shop_id, LOCALTIMESTAMP - INTERVAL '1 day', LOCALTIMESTAMP + INTERVAL '1 year', 150000, 100, 10000
  FROM shops WHERE shop_name = 'Mộc Studio';

-- Voucher toàn sàn (shop_id NULL): giảm 20.000đ cho đơn từ 200.000đ
INSERT INTO vouchers (code, shop_id, start_time, end_time, minimum_order_value, usage_limit, discount_value)
VALUES ('MOCMARKET20K', NULL, LOCALTIMESTAMP - INTERVAL '1 day', LOCALTIMESTAMP + INTERVAL '1 year', 200000, 500, 20000);

-- -----------------------------------------------------------------------------
-- Một lần mua đã hoàn thành (để báo cáo có số liệu): minhanh mua túi tote của Mộc Studio
-- và tai nghe của Sound House → 2 đơn (mỗi shop 1 đơn), thanh toán COD, đi hết quy trình:
-- Pending confirmation → Confirmed → In Transit (có đơn vị vận chuyển + mã vận đơn)
-- → Delivered → (thu tiền COD: payment success) → Completed → chấm 5 sao + bình luận.
-- -----------------------------------------------------------------------------
DO $$
DECLARE
    v_customer INT := (SELECT account_id FROM accounts WHERE email = 'minhanh@example.com');
    v_ghn      INT := (SELECT shipment_id FROM shipments WHERE shipment_name = 'GHN');
    v_shop     INT;
    v_order    INT;
    v_item     RECORD;
BEGIN
    PERFORM fn_add_to_cart(v_customer, (SELECT variant_id FROM variants WHERE sku = 'P02-TC'), 1);
    PERFORM fn_add_to_cart(v_customer, (SELECT variant_id FROM variants WHERE sku = 'P01-TC'), 1);

    FOR v_shop IN
        SELECT DISTINCT p.shop_id
          FROM carts c
          JOIN cart_items ci ON ci.cart_id = c.cart_id
          JOIN variants v    ON v.variant_id = ci.variant_id
          JOIN products p    ON p.product_id = v.product_id
         WHERE c.customer_id = v_customer
         ORDER BY p.shop_id
    LOOP
        -- Địa chỉ NULL = địa chỉ mặc định; phí vận chuyển 30.000đ
        v_order := fn_place_order(v_customer, v_shop, NULL, NULL, 'COD', 30000);

        UPDATE orders SET order_status = 'Confirmed' WHERE order_id = v_order;
        UPDATE orders
           SET shipment_id = v_ghn,
               tracking_code = 'GHN' || LPAD(v_order::TEXT, 8, '0'),
               order_status = 'In Transit'
         WHERE order_id = v_order;
        UPDATE orders SET order_status = 'Delivered' WHERE order_id = v_order;
        UPDATE payments SET status = 'success' WHERE order_id = v_order AND status = 'pending';
        UPDATE orders SET order_status = 'Completed' WHERE order_id = v_order;

        FOR v_item IN SELECT variant_id FROM order_items WHERE order_id = v_order LOOP
            PERFORM fn_review_item(v_customer, v_order, v_item.variant_id, 5,
                                   'Sản phẩm đúng mô tả, giao hàng nhanh.');
        END LOOP;
    END LOOP;
END $$;
