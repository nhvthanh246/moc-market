-- Migration 001: thêm ảnh sản phẩm.
-- image_url là đường dẫn tương đối tới server (vd: /images/product_headphones.jpg)
-- hoặc một URL đầy đủ (https://...). App ghép với địa chỉ server để tải ảnh.
SET search_path TO ecommerce;

ALTER TABLE products ADD COLUMN IF NOT EXISTS image_url text;
