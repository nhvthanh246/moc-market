// Sản phẩm và biến thể của gian hàng mình.
// - Sản phẩm phải có ít nhất 1 biến thể: tạo sản phẩm = INSERT products + các variants trong 1 transaction;
//   trigger trg_product_require_variant chặn xóa biến thể cuối cùng ⇒ không xóa sản phẩm,
//   muốn ngừng bán thì ẩn (hidden) hoặc ngừng kinh doanh (discontinued).
// - Ảnh lưu theo biến thể (variants.image_url); ảnh đại diện sản phẩm = ảnh biến thể đầu tiên có ảnh.
const express = require('express');
const db = require('../../db');
const { AppError, badRequest, notFound } = require('../../errors');
const { requireString, optionalString, toInt, idParam } = require('../../validate');
const { requireSeller } = require('../../middleware/auth');
const { SELLER_PRODUCT_SELECT, productJson, variantJson, withVariants } = require('../product-json');

const router = express.Router();
router.use('/seller/products', requireSeller);
router.use('/seller/variants', requireSeller);

// Thông tin chung của sản phẩm
function readProduct(body) {
  return {
    categoryId: toInt(body.categoryId, 'Danh mục', { min: 1 }),
    name: requireString(body, 'name', 'tên sản phẩm'),
    description: optionalString(body, 'description'),
    imageUrl: optionalString(body, 'imageUrl'),
  };
}

// Biến thể: { sku?, label, color?, size?, price, stockQuantity, imageUrl? }
// label → cột type (bắt buộc); không gửi label thì ghép từ màu / size.
function readVariant(body, defaultImageUrl = null) {
  const color = optionalString(body, 'color');
  const size = optionalString(body, 'size');
  const label = optionalString(body, 'label') || [color, size].filter(Boolean).join(' / ') || 'Mặc định';
  return {
    sku: optionalString(body, 'sku'),
    label,
    color,
    size,
    price: toInt(body.price, 'Giá', { min: 1 }),
    stockQuantity: toInt(body.stockQuantity ?? 0, 'Tồn kho', { min: 0 }),
    imageUrl: optionalString(body, 'imageUrl') ?? defaultImageUrl,
  };
}

// Thêm biến thể. SKU để trống thì tự sinh "SP<mã sản phẩm>-<mã biến thể>".
async function insertVariant(client, productId, v) {
  const { rows: [row] } = await client.query(
    `INSERT INTO variants (variant_id, product_id, sku, type, color, size, unit_price, stock_quantity, image_url)
     SELECT n.id, $1::int, COALESCE($2::varchar, 'SP' || $1::int || '-' || n.id), $3, $4, $5, $6, $7, $8
       FROM (SELECT nextval(pg_get_serial_sequence('variants', 'variant_id'))::int AS id) n
     RETURNING *`,
    [productId, v.sku, v.label, v.color, v.size, v.price, v.stockQuantity, v.imageUrl]
  );
  return row;
}

// Sản phẩm phải thuộc shop của người bán
async function ownProductId(req, productId) {
  const row = await db.queryOne('SELECT product_id FROM products WHERE product_id = $1 AND shop_id = $2',
    [productId, req.user.shopId]);
  if (!row) throw notFound('Không tìm thấy sản phẩm trong gian hàng của bạn');
  return row.product_id;
}

async function loadProduct(productId) {
  const row = await db.queryOne(`${SELLER_PRODUCT_SELECT} WHERE p.product_id = $1`, [productId]);
  const [product] = await withVariants([productJson(row)]);
  return product;
}

// GET /seller/products?status= — mọi sản phẩm của shop (kể cả ẩn, ngừng bán), kèm mọi biến thể
router.get('/seller/products', async (req, res) => {
  const params = [req.user.shopId];
  let where = 'p.shop_id = $1';
  if (req.query.status) {
    params.push(req.query.status);
    where += ' AND p.status = $2';
  }
  const rows = await db.query(`${SELLER_PRODUCT_SELECT} WHERE ${where} ORDER BY p.product_id`, params);
  res.json(await withVariants(rows.map(productJson)));
});

// GET /seller/products/:id
router.get('/seller/products/:id', async (req, res) => {
  res.json(await loadProduct(await ownProductId(req, idParam(req))));
});

// POST /seller/products
// body: { name, description?, categoryId, imageUrl?, variants: [{ sku?, label, color?, size?, price, stockQuantity, imageUrl? }] }
router.post('/seller/products', async (req, res) => {
  const product = readProduct(req.body);
  const variants = req.body.variants;
  if (!Array.isArray(variants) || variants.length === 0) throw badRequest('Sản phẩm phải có ít nhất một biến thể');
  const variantRows = variants.map((v) => readVariant(v, product.imageUrl));

  const productId = await db.withTransaction(async (client) => {
    const { rows: [p] } = await client.query(
      `INSERT INTO products (shop_id, category_id, product_name, description)
       VALUES ($1, $2, $3, $4) RETURNING product_id`,
      [req.user.shopId, product.categoryId, product.name, product.description]
    );
    for (const v of variantRows) await insertVariant(client, p.product_id, v);
    return p.product_id;
  });
  res.status(201).json(await loadProduct(productId));
});

// PUT /seller/products/:id  body: { name, description?, categoryId, imageUrl? }
// Có gửi imageUrl thì cập nhật ảnh cho mọi biến thể của sản phẩm.
router.put('/seller/products/:id', async (req, res) => {
  const productId = await ownProductId(req, idParam(req));
  const product = readProduct(req.body);
  await db.withTransaction(async (client) => {
    await client.query(
      'UPDATE products SET category_id = $2, product_name = $3, description = $4 WHERE product_id = $1',
      [productId, product.categoryId, product.name, product.description]
    );
    if (req.body.imageUrl !== undefined) {
      await client.query('UPDATE variants SET image_url = $2 WHERE product_id = $1', [productId, product.imageUrl]);
    }
  });
  res.json(await loadProduct(productId));
});

// POST /seller/products/:id/hide | /show | /discontinue — đổi trạng thái bán
const STATUS_ACTIONS = { hide: 'hidden', show: 'active', discontinue: 'discontinued' };
router.post('/seller/products/:id/:action', async (req, res, next) => {
  const status = STATUS_ACTIONS[req.params.action];
  if (!status) return next(); // không phải hide/show/discontinue → route khác
  const productId = await ownProductId(req, idParam(req));
  await db.query('UPDATE products SET status = $2 WHERE product_id = $1', [productId, status]);
  res.json(await loadProduct(productId));
});

// POST /seller/products/:id/variants — thêm biến thể
router.post('/seller/products/:id/variants', async (req, res) => {
  const productId = await ownProductId(req, idParam(req));
  const variant = readVariant(req.body);
  const row = await db.withTransaction((client) => insertVariant(client, productId, variant));
  res.status(201).json(variantJson(row));
});

// Biến thể phải thuộc sản phẩm của shop mình
async function ownVariant(req) {
  const row = await db.queryOne(
    `SELECT v.* FROM variants v JOIN products p ON p.product_id = v.product_id
      WHERE v.variant_id = $1 AND p.shop_id = $2`,
    [idParam(req, 'variantId'), req.user.shopId]
  );
  if (!row) throw notFound('Không tìm thấy biến thể trong gian hàng của bạn');
  return row;
}

// PUT /seller/variants/:variantId — sửa SKU (để trống = giữ nguyên), nhãn, màu, size, giá, tồn kho, ảnh
router.put('/seller/variants/:variantId', async (req, res) => {
  const current = await ownVariant(req);
  const v = readVariant(req.body, current.image_url);
  const row = await db.queryOne(
    `UPDATE variants SET sku = COALESCE($2, sku), type = $3, color = $4, size = $5,
            unit_price = $6, stock_quantity = $7, image_url = $8
      WHERE variant_id = $1 RETURNING *`,
    [current.variant_id, v.sku, v.label, v.color, v.size, v.price, v.stockQuantity, v.imageUrl]
  );
  res.json(variantJson(row));
});

// DELETE /seller/variants/:variantId — không xóa được biến thể đã có trong đơn hàng,
// hoặc biến thể cuối cùng của sản phẩm (trigger trg_product_require_variant).
// Biến thể đang nằm trong giỏ của khách sẽ được bỏ khỏi giỏ.
router.delete('/seller/variants/:variantId', async (req, res) => {
  const { variant_id: variantId } = await ownVariant(req);
  const ordered = await db.queryOne('SELECT 1 FROM order_items WHERE variant_id = $1 LIMIT 1', [variantId]);
  if (ordered) {
    throw new AppError(409, 'IN_USE', 'Biến thể đã có trong đơn hàng nên không thể xóa (hãy đặt tồn kho = 0 hoặc ẩn sản phẩm)');
  }
  await db.withTransaction(async (client) => {
    await client.query('DELETE FROM cart_items WHERE variant_id = $1', [variantId]);
    await client.query('DELETE FROM variants WHERE variant_id = $1', [variantId]);
  });
  res.status(204).end();
});

module.exports = router;
