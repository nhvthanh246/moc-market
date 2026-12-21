-- =============================================================================
-- E-commerce marketplace — PostgreSQL schema
-- Yêu cầu: PostgreSQL 15+ (dùng UNIQUE NULLS NOT DISTINCT)
-- Nguồn: ERD và quy tắc nghiệp vụ trong docs/topic proposal_vi.docx (mục 5, 6)
--
-- Những điểm đã sửa so với ERD gốc:
--  1. order_items khóa theo variant_id (không phải product_id) và lưu snapshot
--     đơn giá, tên sản phẩm, nhãn biến thể, tỉ lệ hoa hồng tại thời điểm đặt.
--  2. payments: một đơn có nhiều lần thanh toán (mỗi dòng là một lần thử),
--     tối đa một lần thành công.
--  3. Trạng thái đơn thống nhất 5 bước + hủy:
--     pending → confirmed → shipping → delivered → completed; hủy khi chưa giao.
--  4. Bổ sung thuộc tính còn thiếu: SKU, giá trị giảm của voucher, phí ship,
--     tổng tiền, ngày đặt, mã vận đơn, địa chỉ mặc định, hoa hồng danh mục,
--     vai trò và mật khẩu tài khoản.
--  5. Đánh giá: số sao lưu ở order_items (mỗi món chỉ chấm một lần),
--     bình luận lưu ở reviews (viết được nhiều lần).
--  6. Bỏ cột shops dư thừa ở accounts (dùng shops.owner_id).
--  Ngoài ra: tách "đơn vị vận chuyển" (shipping_carriers) và "vận đơn" (shipments),
--  mỗi tài khoản một giỏ hàng (carts.account_id UNIQUE).
--
-- Tiền tệ: bigint, đơn vị VND (không dùng số thực).
-- =============================================================================

CREATE SCHEMA IF NOT EXISTS ecommerce;
SET search_path TO ecommerce;

-- -----------------------------------------------------------------------------
-- Kiểu liệt kê
-- -----------------------------------------------------------------------------
CREATE TYPE account_role   AS ENUM ('customer', 'admin');   -- seller = có shop
CREATE TYPE account_status AS ENUM ('active', 'locked');
CREATE TYPE shop_status    AS ENUM ('pending', 'active', 'suspended', 'closed');
CREATE TYPE product_status AS ENUM ('active', 'hidden', 'discontinued');
CREATE TYPE discount_type  AS ENUM ('fixed', 'percent');
CREATE TYPE order_status   AS ENUM ('pending', 'confirmed', 'shipping',
                                     'delivered', 'completed', 'cancelled');
CREATE TYPE payment_method AS ENUM ('cod', 'bank_transfer', 'e_wallet', 'card');
CREATE TYPE payment_status AS ENUM ('pending', 'succeeded', 'failed', 'refunded');

-- -----------------------------------------------------------------------------
-- Hàm dùng chung
-- -----------------------------------------------------------------------------
CREATE FUNCTION set_updated_at() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    NEW.updated_at := now();
    RETURN NEW;
END $$;

-- =============================================================================
-- NGƯỜI DÙNG
-- =============================================================================
CREATE TABLE accounts (
    account_id    bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    username      varchar(50)  NOT NULL,
    email         varchar(255) NOT NULL,
    phone         varchar(20)  NOT NULL,
    password_hash text         NOT NULL,
    full_name     varchar(100),
    role          account_role   NOT NULL DEFAULT 'customer',
    status        account_status NOT NULL DEFAULT 'active',
    created_at    timestamptz    NOT NULL DEFAULT now(),
    CONSTRAINT accounts_email_format CHECK (email ~ '^[^@\s]+@[^@\s]+\.[^@\s]+$'),
    CONSTRAINT accounts_phone_format CHECK (phone ~ '^\+?[0-9]{9,15}$')
);
-- Email, SĐT, username là duy nhất (không phân biệt hoa thường với email/username)
CREATE UNIQUE INDEX accounts_username_uq ON accounts (lower(username));
CREATE UNIQUE INDEX accounts_email_uq    ON accounts (lower(email));
CREATE UNIQUE INDEX accounts_phone_uq    ON accounts (phone);

CREATE TABLE addresses (
    address_id      bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    account_id      bigint NOT NULL REFERENCES accounts ON DELETE CASCADE,
    label           varchar(50)  NOT NULL,          -- "Nhà riêng", "Cơ quan"
    recipient_name  varchar(100) NOT NULL,
    recipient_phone varchar(20)  NOT NULL,
    address_line    text         NOT NULL,
    is_default      boolean      NOT NULL DEFAULT false
);
CREATE INDEX addresses_account_idx ON addresses (account_id);
-- Tối đa một địa chỉ mặc định / tài khoản
CREATE UNIQUE INDEX addresses_one_default_uq ON addresses (account_id) WHERE is_default;

-- Đúng một địa chỉ mặc định: địa chỉ đầu tiên tự thành mặc định; đặt mặc định mới
-- thì bỏ mặc định cũ; xóa địa chỉ mặc định thì chuyển sang địa chỉ khác.
CREATE FUNCTION addresses_keep_one_default() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF TG_OP = 'INSERT' THEN
        IF NOT EXISTS (SELECT 1 FROM addresses WHERE account_id = NEW.account_id) THEN
            NEW.is_default := true;
        END IF;
    ELSIF TG_OP = 'UPDATE' AND OLD.is_default AND NOT NEW.is_default
          AND pg_trigger_depth() = 1 THEN
        RAISE EXCEPTION 'Phải đặt địa chỉ khác làm mặc định thay vì bỏ mặc định';
    END IF;

    IF NEW.is_default THEN
        UPDATE addresses SET is_default = false
         WHERE account_id = NEW.account_id AND is_default
           AND address_id <> NEW.address_id;
    END IF;
    RETURN NEW;
END $$;

CREATE TRIGGER addresses_default_biu
    BEFORE INSERT OR UPDATE OF is_default ON addresses
    FOR EACH ROW EXECUTE FUNCTION addresses_keep_one_default();

CREATE FUNCTION addresses_reassign_default() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF OLD.is_default THEN
        UPDATE addresses SET is_default = true
         WHERE address_id = (SELECT address_id FROM addresses
                              WHERE account_id = OLD.account_id
                              ORDER BY address_id LIMIT 1);
    END IF;
    RETURN NULL;
END $$;

CREATE TRIGGER addresses_default_ad
    AFTER DELETE ON addresses
    FOR EACH ROW EXECUTE FUNCTION addresses_reassign_default();

-- Mỗi tài khoản sở hữu tối đa một gian hàng; mỗi gian hàng thuộc đúng một tài khoản
CREATE TABLE shops (
    shop_id     bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    owner_id    bigint NOT NULL UNIQUE REFERENCES accounts ON DELETE RESTRICT,
    name        varchar(100) NOT NULL UNIQUE,
    description text,
    status      shop_status NOT NULL DEFAULT 'pending',
    created_at  timestamptz NOT NULL DEFAULT now()
);

-- =============================================================================
-- SẢN PHẨM
-- =============================================================================
CREATE TABLE categories (
    category_id     bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    parent_id       bigint REFERENCES categories ON DELETE RESTRICT,
    name            varchar(100) NOT NULL,
    commission_rate numeric(5,4) NOT NULL DEFAULT 0
                    CHECK (commission_rate BETWEEN 0 AND 1),   -- 0.05 = 5%
    CONSTRAINT categories_not_own_parent CHECK (parent_id <> category_id),
    CONSTRAINT categories_name_uq UNIQUE NULLS NOT DISTINCT (parent_id, name)
);
CREATE INDEX categories_parent_idx ON categories (parent_id);

-- Chặn vòng lặp trong cây danh mục
CREATE FUNCTION categories_no_cycle() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.parent_id IS NOT NULL AND EXISTS (
        WITH RECURSIVE ancestors AS (
            SELECT category_id, parent_id FROM categories WHERE category_id = NEW.parent_id
            UNION ALL
            SELECT c.category_id, c.parent_id
              FROM categories c JOIN ancestors a ON c.category_id = a.parent_id
        )
        SELECT 1 FROM ancestors WHERE category_id = NEW.category_id
    ) THEN
        RAISE EXCEPTION 'Danh mục % tạo thành vòng lặp', NEW.category_id;
    END IF;
    RETURN NEW;
END $$;

CREATE TRIGGER categories_no_cycle_bu
    BEFORE UPDATE OF parent_id ON categories
    FOR EACH ROW EXECUTE FUNCTION categories_no_cycle();

CREATE TABLE products (
    product_id  bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    shop_id     bigint NOT NULL REFERENCES shops ON DELETE RESTRICT,
    category_id bigint NOT NULL REFERENCES categories ON DELETE RESTRICT,
    name        varchar(200) NOT NULL,
    description text,
    status      product_status NOT NULL DEFAULT 'active',  -- ẩn / ngừng bán
    created_at  timestamptz NOT NULL DEFAULT now(),
    updated_at  timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX products_shop_idx     ON products (shop_id);
CREATE INDEX products_category_idx ON products (category_id);

CREATE TRIGGER products_updated_at
    BEFORE UPDATE ON products
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- Giá và tồn kho quản lý theo biến thể
CREATE TABLE product_variants (
    variant_id     bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    product_id     bigint NOT NULL REFERENCES products ON DELETE CASCADE,
    sku            varchar(64) NOT NULL UNIQUE,
    color          varchar(50),
    size           varchar(20),
    price          bigint  NOT NULL CHECK (price > 0),
    stock_quantity integer NOT NULL DEFAULT 0 CHECK (stock_quantity >= 0),
    is_active      boolean NOT NULL DEFAULT true,
    CONSTRAINT product_variants_option_uq UNIQUE NULLS NOT DISTINCT (product_id, color, size)
);
CREATE INDEX product_variants_product_idx ON product_variants (product_id);

-- Mỗi sản phẩm có ít nhất một biến thể (kiểm tra khi COMMIT)
CREATE FUNCTION products_require_variant() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE
    v_product_id bigint;
BEGIN
    IF TG_TABLE_NAME = 'products' THEN
        v_product_id := NEW.product_id;
    ELSE
        v_product_id := OLD.product_id;
    END IF;

    IF EXISTS (SELECT 1 FROM products WHERE product_id = v_product_id)
       AND NOT EXISTS (SELECT 1 FROM product_variants WHERE product_id = v_product_id) THEN
        RAISE EXCEPTION 'Sản phẩm % phải có ít nhất một biến thể', v_product_id;
    END IF;
    RETURN NULL;
END $$;

CREATE CONSTRAINT TRIGGER products_require_variant_ai
    AFTER INSERT ON products
    DEFERRABLE INITIALLY DEFERRED
    FOR EACH ROW EXECUTE FUNCTION products_require_variant();

CREATE CONSTRAINT TRIGGER product_variants_require_variant_adu
    AFTER DELETE OR UPDATE OF product_id ON product_variants
    DEFERRABLE INITIALLY DEFERRED
    FOR EACH ROW EXECUTE FUNCTION products_require_variant();

-- =============================================================================
-- GIAO DỊCH
-- =============================================================================
CREATE TABLE carts (
    cart_id    bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    account_id bigint NOT NULL UNIQUE REFERENCES accounts ON DELETE CASCADE,
    created_at timestamptz NOT NULL DEFAULT now()
);

-- Mỗi cặp (giỏ, biến thể) chỉ xuất hiện một lần, số lượng > 0
CREATE TABLE cart_items (
    cart_id    bigint  NOT NULL REFERENCES carts ON DELETE CASCADE,
    variant_id bigint  NOT NULL REFERENCES product_variants ON DELETE CASCADE,
    quantity   integer NOT NULL CHECK (quantity > 0),
    added_at   timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (cart_id, variant_id)
);
CREATE INDEX cart_items_variant_idx ON cart_items (variant_id);

-- shop_id NULL = voucher toàn sàn
CREATE TABLE vouchers (
    voucher_id      bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    code            varchar(32) NOT NULL,
    shop_id         bigint REFERENCES shops ON DELETE CASCADE,
    discount_type   discount_type NOT NULL,
    discount_value  bigint  NOT NULL CHECK (discount_value > 0),  -- VND hoặc %
    max_discount    bigint  CHECK (max_discount > 0),             -- trần cho loại %
    min_order_value bigint  NOT NULL DEFAULT 0 CHECK (min_order_value >= 0),
    start_at        timestamptz NOT NULL,
    end_at          timestamptz NOT NULL,
    usage_limit     integer NOT NULL CHECK (usage_limit > 0),
    used_count      integer NOT NULL DEFAULT 0,
    refund_usage_on_cancel boolean NOT NULL DEFAULT true,
    is_active       boolean NOT NULL DEFAULT true,   -- tắt thì không dùng được (giữ nguyên ngày hiệu lực)
    created_at      timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT vouchers_period_valid  CHECK (end_at > start_at),
    CONSTRAINT vouchers_usage_valid   CHECK (used_count BETWEEN 0 AND usage_limit),
    CONSTRAINT vouchers_percent_valid CHECK (discount_type <> 'percent' OR discount_value <= 100)
);
CREATE UNIQUE INDEX vouchers_code_uq ON vouchers (upper(code));
CREATE INDEX vouchers_shop_idx ON vouchers (shop_id);

-- Đơn vị vận chuyển (GHN, GHTK, ...)
CREATE TABLE shipping_carriers (
    carrier_id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name       varchar(100) NOT NULL UNIQUE,
    is_active  boolean NOT NULL DEFAULT true
);

-- Mỗi đơn thuộc đúng một khách hàng và một gian hàng; địa chỉ là bản chụp
CREATE TABLE orders (
    order_id        bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    customer_id     bigint NOT NULL REFERENCES accounts ON DELETE RESTRICT,
    shop_id         bigint NOT NULL REFERENCES shops    ON DELETE RESTRICT,
    voucher_id      bigint REFERENCES vouchers ON DELETE RESTRICT,
    recipient_name  varchar(100) NOT NULL,
    recipient_phone varchar(20)  NOT NULL,
    shipping_address text        NOT NULL,
    subtotal        bigint NOT NULL DEFAULT 0 CHECK (subtotal >= 0),   -- tự tính từ order_items
    shipping_fee    bigint NOT NULL DEFAULT 0 CHECK (shipping_fee >= 0),
    discount_amount bigint NOT NULL DEFAULT 0 CHECK (discount_amount >= 0),
    total_amount    bigint GENERATED ALWAYS AS (subtotal + shipping_fee - discount_amount) STORED,
    status          order_status NOT NULL DEFAULT 'pending',
    cancel_reason   text,
    created_at      timestamptz NOT NULL DEFAULT now(),
    updated_at      timestamptz NOT NULL DEFAULT now(),
    cancelled_at    timestamptz,
    completed_at    timestamptz,
    -- Tổng tiền luôn không âm
    CONSTRAINT orders_discount_not_exceed CHECK (discount_amount <= subtotal + shipping_fee),
    CONSTRAINT orders_voucher_has_discount CHECK (voucher_id IS NOT NULL OR discount_amount = 0)
);
CREATE INDEX orders_customer_idx ON orders (customer_id, created_at DESC);
CREATE INDEX orders_shop_idx     ON orders (shop_id, status, created_at DESC);
CREATE INDEX orders_voucher_idx  ON orders (voucher_id);

CREATE TRIGGER orders_updated_at
    BEFORE UPDATE ON orders
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- Chi tiết đơn: snapshot giá/tên/hoa hồng; số sao (1 lần) cho món đã mua
CREATE TABLE order_items (
    order_id        bigint  NOT NULL REFERENCES orders ON DELETE CASCADE,
    variant_id      bigint  NOT NULL REFERENCES product_variants ON DELETE RESTRICT,
    product_name    varchar(200) NOT NULL,
    variant_label   varchar(100) NOT NULL,
    unit_price      bigint  NOT NULL CHECK (unit_price > 0),
    quantity        integer NOT NULL CHECK (quantity > 0),
    line_total      bigint GENERATED ALWAYS AS (unit_price * quantity) STORED,
    commission_rate numeric(5,4) NOT NULL CHECK (commission_rate BETWEEN 0 AND 1),
    rating          smallint CHECK (rating BETWEEN 1 AND 5),
    rated_at        timestamptz,
    PRIMARY KEY (order_id, variant_id),
    CONSTRAINT order_items_rating_time CHECK ((rating IS NULL) = (rated_at IS NULL))
);
CREATE INDEX order_items_variant_idx ON order_items (variant_id);

-- Bình luận: viết được nhiều lần cho món đã mua trong đơn đã hoàn thành
CREATE TABLE reviews (
    review_id  bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    order_id   bigint NOT NULL,
    variant_id bigint NOT NULL,
    comment    text   NOT NULL CHECK (length(btrim(comment)) > 0),
    created_at timestamptz NOT NULL DEFAULT now(),
    FOREIGN KEY (order_id, variant_id) REFERENCES order_items ON DELETE CASCADE
);
CREATE INDEX reviews_item_idx ON reviews (order_id, variant_id);

-- Mỗi dòng là một lần thanh toán (kể cả thất bại); tối đa một lần thành công
CREATE TABLE payments (
    payment_id      bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    order_id        bigint NOT NULL REFERENCES orders ON DELETE CASCADE,
    method          payment_method NOT NULL,
    status          payment_status NOT NULL DEFAULT 'pending',
    amount          bigint NOT NULL CHECK (amount > 0),
    transaction_ref varchar(100),
    created_at      timestamptz NOT NULL DEFAULT now(),
    paid_at         timestamptz,
    CONSTRAINT payments_paid_at_valid
        CHECK ((status IN ('succeeded', 'refunded')) = (paid_at IS NOT NULL))
);
CREATE INDEX payments_order_idx ON payments (order_id);
CREATE UNIQUE INDEX payments_one_success_uq ON payments (order_id) WHERE status = 'succeeded';

-- Vận đơn: mỗi đơn tối đa một vận đơn, mã theo dõi duy nhất
CREATE TABLE shipments (
    shipment_id   bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    order_id      bigint NOT NULL UNIQUE REFERENCES orders ON DELETE CASCADE,
    carrier_id    bigint NOT NULL REFERENCES shipping_carriers ON DELETE RESTRICT,
    tracking_code varchar(50) NOT NULL UNIQUE,
    created_at    timestamptz NOT NULL DEFAULT now(),
    delivered_at  timestamptz
);
CREATE INDEX shipments_carrier_idx ON shipments (carrier_id);

-- =============================================================================
-- RÀNG BUỘC NGHIỆP VỤ BẰNG TRIGGER
-- =============================================================================

-- Voucher của shop chỉ dùng cho đơn của shop đó
CREATE FUNCTION orders_check_voucher_shop() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.voucher_id IS NOT NULL AND EXISTS (
        SELECT 1 FROM vouchers
         WHERE voucher_id = NEW.voucher_id
           AND shop_id IS NOT NULL AND shop_id <> NEW.shop_id
    ) THEN
        RAISE EXCEPTION 'Voucher % không thuộc gian hàng của đơn %', NEW.voucher_id, NEW.order_id;
    END IF;
    RETURN NEW;
END $$;

CREATE TRIGGER orders_voucher_shop_biu
    BEFORE INSERT OR UPDATE OF voucher_id, shop_id ON orders
    FOR EACH ROW EXECUTE FUNCTION orders_check_voucher_shop();

-- Trình tự trạng thái đơn:
--   pending → confirmed → shipping → delivered → completed
--   pending | confirmed → cancelled (chưa chuyển sang "Đang giao")
CREATE FUNCTION orders_check_status() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF TG_OP = 'INSERT' THEN
        IF NEW.status <> 'pending' THEN
            RAISE EXCEPTION 'Đơn mới phải ở trạng thái pending';
        END IF;
        RETURN NEW;
    END IF;

    IF NEW.status = OLD.status THEN
        RETURN NEW;
    END IF;

    IF NOT (
           (OLD.status = 'pending'   AND NEW.status IN ('confirmed', 'cancelled'))
        OR (OLD.status = 'confirmed' AND NEW.status IN ('shipping', 'cancelled'))
        OR (OLD.status = 'shipping'  AND NEW.status = 'delivered')
        OR (OLD.status = 'delivered' AND NEW.status = 'completed')
    ) THEN
        RAISE EXCEPTION 'Không thể chuyển đơn % từ % sang %', OLD.order_id, OLD.status, NEW.status;
    END IF;

    IF NEW.status = 'shipping'
       AND NOT EXISTS (SELECT 1 FROM shipments WHERE order_id = NEW.order_id) THEN
        RAISE EXCEPTION 'Đơn % chưa có vận đơn', NEW.order_id;
    END IF;

    IF NEW.status = 'cancelled' THEN
        NEW.cancelled_at := now();
    ELSIF NEW.status = 'completed' THEN
        NEW.completed_at := now();
    END IF;
    RETURN NEW;
END $$;

CREATE TRIGGER orders_status_biu
    BEFORE INSERT OR UPDATE OF status ON orders
    FOR EACH ROW EXECUTE FUNCTION orders_check_status();

-- Hủy đơn: hoàn tồn kho và (nếu chính sách cho phép) hoàn lượt voucher.
-- Chỉ chạy một lần vì cancelled là trạng thái cuối.
CREATE FUNCTION orders_on_cancel() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    UPDATE product_variants pv
       SET stock_quantity = pv.stock_quantity + oi.quantity
      FROM order_items oi
     WHERE oi.order_id = NEW.order_id AND pv.variant_id = oi.variant_id;

    IF NEW.voucher_id IS NOT NULL THEN
        UPDATE vouchers
           SET used_count = used_count - 1
         WHERE voucher_id = NEW.voucher_id AND refund_usage_on_cancel AND used_count > 0;
    END IF;

    UPDATE payments SET status = 'failed'
     WHERE order_id = NEW.order_id AND status = 'pending';
    RETURN NULL;
END $$;

CREATE TRIGGER orders_cancel_au
    AFTER UPDATE OF status ON orders
    FOR EACH ROW
    WHEN (NEW.status = 'cancelled' AND OLD.status <> 'cancelled')
    EXECUTE FUNCTION orders_on_cancel();

-- Chi tiết đơn: biến thể phải thuộc gian hàng của đơn; chỉ sửa khi đơn còn pending
CREATE FUNCTION order_items_check() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE
    v_order_shop   bigint;
    v_order_status order_status;
    v_variant_shop bigint;
BEGIN
    SELECT shop_id, status INTO v_order_shop, v_order_status
      FROM orders WHERE order_id = NEW.order_id;

    IF v_order_status <> 'pending' THEN
        RAISE EXCEPTION 'Không thể sửa chi tiết của đơn % (trạng thái %)', NEW.order_id, v_order_status;
    END IF;

    SELECT p.shop_id INTO v_variant_shop
      FROM product_variants pv JOIN products p USING (product_id)
     WHERE pv.variant_id = NEW.variant_id;

    IF v_variant_shop IS DISTINCT FROM v_order_shop THEN
        RAISE EXCEPTION 'Biến thể % không thuộc gian hàng của đơn %', NEW.variant_id, NEW.order_id;
    END IF;
    RETURN NEW;
END $$;

CREATE TRIGGER order_items_check_biu
    BEFORE INSERT OR UPDATE OF order_id, variant_id, unit_price, quantity ON order_items
    FOR EACH ROW EXECUTE FUNCTION order_items_check();

-- Giữ orders.subtotal = tổng line_total
CREATE FUNCTION order_items_sync_subtotal() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE
    v_order_id bigint;
BEGIN
    FOR v_order_id IN
        SELECT DISTINCT id FROM (
            SELECT (CASE WHEN TG_OP <> 'DELETE' THEN NEW.order_id END) AS id
            UNION ALL
            SELECT (CASE WHEN TG_OP <> 'INSERT' THEN OLD.order_id END)
        ) ids WHERE id IS NOT NULL
    LOOP
        UPDATE orders o
           SET subtotal = COALESCE((SELECT sum(line_total) FROM order_items
                                     WHERE order_id = v_order_id), 0)
         WHERE o.order_id = v_order_id;
    END LOOP;
    RETURN NULL;
END $$;

CREATE TRIGGER order_items_subtotal_aiud
    AFTER INSERT OR DELETE OR UPDATE OF unit_price, quantity, order_id ON order_items
    FOR EACH ROW EXECUTE FUNCTION order_items_sync_subtotal();

-- Chấm sao: chỉ khi đơn hoàn thành, và chỉ một lần
CREATE FUNCTION order_items_check_rating() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF OLD.rating IS NOT NULL THEN
        RAISE EXCEPTION 'Sản phẩm trong đơn % đã được chấm sao', NEW.order_id;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM orders WHERE order_id = NEW.order_id AND status = 'completed') THEN
        RAISE EXCEPTION 'Chỉ được đánh giá đơn đã hoàn thành';
    END IF;
    NEW.rated_at := now();
    RETURN NEW;
END $$;

CREATE TRIGGER order_items_rating_bu
    BEFORE UPDATE OF rating ON order_items
    FOR EACH ROW
    WHEN (NEW.rating IS DISTINCT FROM OLD.rating)
    EXECUTE FUNCTION order_items_check_rating();

-- Bình luận: chỉ khi đơn hoàn thành
CREATE FUNCTION reviews_check_order() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM orders WHERE order_id = NEW.order_id AND status = 'completed') THEN
        RAISE EXCEPTION 'Chỉ được đánh giá đơn đã hoàn thành';
    END IF;
    RETURN NEW;
END $$;

CREATE TRIGGER reviews_check_biu
    BEFORE INSERT OR UPDATE OF order_id, variant_id ON reviews
    FOR EACH ROW EXECUTE FUNCTION reviews_check_order();

-- Thanh toán thành công phải đúng bằng tổng tiền đơn
CREATE FUNCTION payments_check_amount() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.status = 'succeeded' AND NEW.amount <>
       (SELECT total_amount FROM orders WHERE order_id = NEW.order_id) THEN
        RAISE EXCEPTION 'Số tiền thanh toán không khớp tổng tiền đơn %', NEW.order_id;
    END IF;
    RETURN NEW;
END $$;

CREATE TRIGGER payments_amount_biu
    BEFORE INSERT OR UPDATE OF status, amount ON payments
    FOR EACH ROW EXECUTE FUNCTION payments_check_amount();

-- =============================================================================
-- ĐẶT HÀNG
-- =============================================================================
-- Đặt hàng từ giỏ: tách mỗi shop một đơn, khóa biến thể, kiểm tra tồn kho,
-- chụp giá/địa chỉ, trừ kho, áp voucher, xóa giỏ. Lỗi bất kỳ → rollback toàn bộ.
--   p_voucher_codes: {"<shop_id>": "MA_VOUCHER", ...}
--   p_shipping_fees: {"<shop_id>": 30000, ...}  (thiếu → 0)
CREATE FUNCTION checkout(
    p_customer_id   bigint,
    p_address_id    bigint,
    p_voucher_codes jsonb DEFAULT '{}'::jsonb,
    p_shipping_fees jsonb DEFAULT '{}'::jsonb
) RETURNS SETOF bigint LANGUAGE plpgsql AS $$
DECLARE
    v_cart_id  bigint;
    v_address  addresses%ROWTYPE;
    v_shop     record;
    v_item     record;
    v_order_id bigint;
    v_fee      bigint;
    v_code     text;
    v_voucher  vouchers%ROWTYPE;
    v_subtotal bigint;
    v_discount bigint;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM accounts WHERE account_id = p_customer_id AND status = 'active') THEN
        RAISE EXCEPTION 'Tài khoản % không tồn tại hoặc đã bị khóa', p_customer_id;
    END IF;

    SELECT * INTO v_address FROM addresses
     WHERE address_id = p_address_id AND account_id = p_customer_id;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Địa chỉ % không thuộc tài khoản %', p_address_id, p_customer_id;
    END IF;

    SELECT cart_id INTO v_cart_id FROM carts WHERE account_id = p_customer_id;
    IF v_cart_id IS NULL OR NOT EXISTS (SELECT 1 FROM cart_items WHERE cart_id = v_cart_id) THEN
        RAISE EXCEPTION 'Giỏ hàng trống';
    END IF;

    -- Khóa các biến thể theo thứ tự cố định để tránh deadlock và bán vượt kho
    PERFORM 1 FROM product_variants
     WHERE variant_id IN (SELECT variant_id FROM cart_items WHERE cart_id = v_cart_id)
     ORDER BY variant_id
       FOR UPDATE;

    FOR v_shop IN
        SELECT DISTINCT s.shop_id, s.name, s.status
          FROM cart_items ci
          JOIN product_variants pv USING (variant_id)
          JOIN products p USING (product_id)
          JOIN shops s ON s.shop_id = p.shop_id
         WHERE ci.cart_id = v_cart_id
         ORDER BY s.shop_id
    LOOP
        IF v_shop.status <> 'active' THEN
            RAISE EXCEPTION 'Gian hàng % hiện không hoạt động', v_shop.name;
        END IF;

        v_fee := COALESCE((p_shipping_fees ->> v_shop.shop_id::text)::bigint, 0);

        INSERT INTO orders (customer_id, shop_id, recipient_name, recipient_phone,
                            shipping_address, shipping_fee)
        VALUES (p_customer_id, v_shop.shop_id, v_address.recipient_name,
                v_address.recipient_phone, v_address.address_line, v_fee)
        RETURNING order_id INTO v_order_id;

        FOR v_item IN
            SELECT ci.variant_id, ci.quantity, pv.sku, pv.price, pv.stock_quantity,
                   pv.is_active, pv.color, pv.size,
                   p.name AS product_name, p.status AS product_status, c.commission_rate
              FROM cart_items ci
              JOIN product_variants pv USING (variant_id)
              JOIN products p USING (product_id)
              JOIN categories c USING (category_id)
             WHERE ci.cart_id = v_cart_id AND p.shop_id = v_shop.shop_id
        LOOP
            IF NOT v_item.is_active OR v_item.product_status <> 'active' THEN
                RAISE EXCEPTION 'Sản phẩm % (SKU %) đã ngừng bán', v_item.product_name, v_item.sku;
            END IF;
            IF v_item.quantity > v_item.stock_quantity THEN
                RAISE EXCEPTION 'SKU % chỉ còn % sản phẩm', v_item.sku, v_item.stock_quantity;
            END IF;

            INSERT INTO order_items (order_id, variant_id, product_name, variant_label,
                                     unit_price, quantity, commission_rate)
            VALUES (v_order_id, v_item.variant_id, v_item.product_name,
                    COALESCE(NULLIF(concat_ws(' / ', v_item.color, v_item.size), ''), 'Mặc định'),
                    v_item.price, v_item.quantity, v_item.commission_rate);

            UPDATE product_variants
               SET stock_quantity = stock_quantity - v_item.quantity
             WHERE variant_id = v_item.variant_id;
        END LOOP;

        v_code := p_voucher_codes ->> v_shop.shop_id::text;
        IF v_code IS NOT NULL THEN
            SELECT * INTO v_voucher FROM vouchers WHERE upper(code) = upper(v_code) FOR UPDATE;
            IF NOT FOUND THEN
                RAISE EXCEPTION 'Voucher % không tồn tại', v_code;
            END IF;
            IF v_voucher.shop_id IS NOT NULL AND v_voucher.shop_id <> v_shop.shop_id THEN
                RAISE EXCEPTION 'Voucher % không áp dụng cho gian hàng %', v_code, v_shop.name;
            END IF;
            IF NOT v_voucher.is_active THEN
                RAISE EXCEPTION 'Voucher % đã ngừng áp dụng', v_code;
            END IF;
            IF now() < v_voucher.start_at OR now() > v_voucher.end_at THEN
                RAISE EXCEPTION 'Voucher % ngoài thời gian hiệu lực', v_code;
            END IF;
            IF v_voucher.used_count >= v_voucher.usage_limit THEN
                RAISE EXCEPTION 'Voucher % đã hết lượt sử dụng', v_code;
            END IF;

            SELECT subtotal INTO v_subtotal FROM orders WHERE order_id = v_order_id;
            IF v_subtotal < v_voucher.min_order_value THEN
                RAISE EXCEPTION 'Đơn chưa đạt giá trị tối thiểu % để dùng voucher %',
                    v_voucher.min_order_value, v_code;
            END IF;

            IF v_voucher.discount_type = 'fixed' THEN
                v_discount := v_voucher.discount_value;
            ELSE
                v_discount := v_subtotal * v_voucher.discount_value / 100;
            END IF;
            IF v_voucher.max_discount IS NOT NULL THEN
                v_discount := least(v_discount, v_voucher.max_discount);
            END IF;
            v_discount := least(v_discount, v_subtotal + v_fee);

            UPDATE orders SET voucher_id = v_voucher.voucher_id, discount_amount = v_discount
             WHERE order_id = v_order_id;
            UPDATE vouchers SET used_count = used_count + 1
             WHERE voucher_id = v_voucher.voucher_id;
        END IF;

        RETURN NEXT v_order_id;
    END LOOP;

    DELETE FROM cart_items WHERE cart_id = v_cart_id;
END $$;

-- =============================================================================
-- VIEW: GIÁ TRỊ DẪN XUẤT VÀ BÁO CÁO
-- =============================================================================

-- Điểm đánh giá trung bình (tính từ dữ liệu, không lưu cứng)
CREATE VIEW product_rating_stats AS
SELECT p.product_id,
       round(avg(oi.rating), 2) AS avg_rating,
       count(oi.rating)         AS rating_count
  FROM products p
  LEFT JOIN product_variants pv ON pv.product_id = p.product_id
  LEFT JOIN order_items oi      ON oi.variant_id = pv.variant_id
 GROUP BY p.product_id;

CREATE VIEW shop_rating_stats AS
SELECT s.shop_id,
       round(avg(oi.rating), 2) AS avg_rating,
       count(oi.rating)         AS rating_count
  FROM shops s
  LEFT JOIN orders o       ON o.shop_id = s.shop_id
  LEFT JOIN order_items oi ON oi.order_id = o.order_id
 GROUP BY s.shop_id;

-- Cảnh báo sắp hết hàng (ngưỡng 5)
CREATE VIEW low_stock_variants AS
SELECT p.shop_id, p.product_id, p.name AS product_name, pv.variant_id, pv.sku, pv.stock_quantity
  FROM product_variants pv JOIN products p USING (product_id)
 WHERE pv.is_active AND p.status = 'active' AND pv.stock_quantity <= 5;

-- Doanh thu (đơn hoàn thành) theo shop theo tháng, kèm hoa hồng sàn
CREATE VIEW shop_monthly_revenue AS
SELECT o.shop_id,
       date_trunc('month', o.completed_at)::date AS month,
       count(DISTINCT o.order_id)                AS completed_orders,
       sum(oi.line_total)                        AS gross_revenue,
       round(sum(oi.line_total * oi.commission_rate)) AS platform_commission
  FROM orders o JOIN order_items oi USING (order_id)
 WHERE o.status = 'completed'
 GROUP BY o.shop_id, date_trunc('month', o.completed_at);

-- Doanh thu theo danh mục theo tháng
CREATE VIEW category_monthly_revenue AS
SELECT p.category_id,
       date_trunc('month', o.completed_at)::date AS month,
       sum(oi.quantity)   AS units_sold,
       sum(oi.line_total) AS gross_revenue,
       round(sum(oi.line_total * oi.commission_rate)) AS platform_commission
  FROM orders o
  JOIN order_items oi     USING (order_id)
  JOIN product_variants pv ON pv.variant_id = oi.variant_id
  JOIN products p          ON p.product_id = pv.product_id
 WHERE o.status = 'completed'
 GROUP BY p.category_id, date_trunc('month', o.completed_at);

-- Sản phẩm bán chạy (toàn thời gian; lọc thêm theo shop_id khi truy vấn)
CREATE VIEW product_sales AS
SELECT p.shop_id, p.product_id, p.name,
       sum(oi.quantity)   AS units_sold,
       sum(oi.line_total) AS gross_revenue
  FROM orders o
  JOIN order_items oi      USING (order_id)
  JOIN product_variants pv ON pv.variant_id = oi.variant_id
  JOIN products p          ON p.product_id = pv.product_id
 WHERE o.status = 'completed'
 GROUP BY p.shop_id, p.product_id, p.name;

-- Tỉ lệ hủy đơn theo shop
CREATE VIEW shop_cancellation_rate AS
SELECT shop_id,
       count(*)                                     AS total_orders,
       count(*) FILTER (WHERE status = 'cancelled') AS cancelled_orders,
       round(count(*) FILTER (WHERE status = 'cancelled')::numeric / count(*), 4) AS cancel_rate
  FROM orders
 GROUP BY shop_id;
