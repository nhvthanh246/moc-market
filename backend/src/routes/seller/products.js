// Sản phẩm và biến thể của gian hàng mình.
const express = require('express');
const db = require('../../db');
const { badRequest, notFound } = require('../../errors');
const { requireString, optionalString, toInt, idParam } = require('../../validate');
const { requireSeller } = require('../../middleware/auth');
const { PRODUCT_SELECT, productJson, variantJson, withVariants } = require('../product-json');

const router = express.Router();
router.use('/seller/products', requireSeller);
router.use('/seller/variants', requireSeller);

// Đọc thông tin sản phẩm: [category_id, name, description, image_url]
function readProduct(body) {
  return [
    toInt(body.categoryId, 'Danh mục', { min: 1 }),
    requireString(body, 'name', 'tên sản phẩm'),
    optionalString(body, 'description'),
    optionalString(body, 'imageUrl'),
  ];
}

// Đọc biến thể: [sku, color, size, price, stock_quantity, is_active]
function readVariant(body) {
  return [
    requireString(body, 'sku', 'mã SKU'),
    optionalString(body, 'color'),
    optionalString(body, 'size'),
    toInt(body.price, 'Giá', { min: 1 }),
    toInt(body.stockQuantity ?? 0, 'Tồn kho', { min: 0 }),
    body.isActive !== false,
  ];
}

// Sản phẩm phải thuộc shop của người bán
async function ownProductId(req, productId) {
  const row = await db.queryOne('SELECT product_id FROM products WHERE product_id = $1 AND shop_id = $2',
    [productId, req.user.shopId]);
  if (!row) throw notFound('Không tìm thấy sản phẩm trong gian hàng của bạn');
  return row.product_id;
}

async function loadProduct(productId) {
  const row = await db.queryOne(
    `SELECT p.*, s.name AS shop_name, c.name AS category_name, v.*, r.avg_rating, r.rating_count
     ${PRODUCT_SELECT} WHERE p.product_id = $1`,
    [productId]
  );
  const variants = await db.query('SELECT * FROM product_variants WHERE product_id = $1 ORDER BY variant_id', [productId]);
  return { ...productJson(row), variants: variants.map(variantJson) };
}

// GET /seller/products?status= — mọi sản phẩm của shop (kể cả ẩn, ngừng bán), kèm mọi biến thể
router.get('/seller/products', async (req, res) => {
  const params = [req.user.shopId];
  let where = 'p.shop_id = $1';
  if (req.query.status) {
    params.push(req.query.status);
    where += ' AND p.status = $2';
  }
  const rows = await db.query(
    `SELECT p.*, s.name AS shop_name, c.name AS category_name, v.*, r.avg_rating, r.rating_count
     ${PRODUCT_SELECT} WHERE ${where} ORDER BY p.product_id`,
    params
  );
  res.json(await withVariants(rows.map(productJson), { activeOnly: false }));
});

// GET /seller/products/:id
router.get('/seller/products/:id', async (req, res) => {
  res.json(await loadProduct(await ownProductId(req, idParam(req))));
});

// POST /seller/products — body: { categoryId, name, description, imageUrl, variants: [{ sku, color, size, price, stockQuantity }] }
router.post('/seller/products', async (req, res) => {
  const product = readProduct(req.body);
  const variants = req.body.variants;
  if (!Array.isArray(variants) || variants.length === 0) throw badRequest('Sản phẩm phải có ít nhất một biến thể');
  const variantRows = variants.map(readVariant);

  const productId = await db.withTransaction(async (client) => {
    const { rows: [p] } = await client.query(
      `INSERT INTO products (shop_id, category_id, name, description, image_url)
       VALUES ($1, $2, $3, $4, $5) RETURNING product_id`,
      [req.user.shopId, ...product]
    );
    for (const v of variantRows) {
      await client.query(
        `INSERT INTO product_variants (product_id, sku, color, size, price, stock_quantity, is_active)
         VALUES ($1, $2, $3, $4, $5, $6, $7)`,
        [p.product_id, ...v]
      );
    }
    return p.product_id;
  });
  res.status(201).json(await loadProduct(productId));
});

// PUT /seller/products/:id — sửa thông tin chung
router.put('/seller/products/:id', async (req, res) => {
  const productId = await ownProductId(req, idParam(req));
  await db.query(
    'UPDATE products SET category_id = $2, name = $3, description = $4, image_url = $5 WHERE product_id = $1',
    [productId, ...readProduct(req.body)]
  );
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

// DELETE /seller/products/:id — chỉ xóa được khi chưa có ai đặt mua (nếu đã có, hãy ngừng bán)
router.delete('/seller/products/:id', async (req, res) => {
  const productId = await ownProductId(req, idParam(req));
  await db.query('DELETE FROM products WHERE product_id = $1', [productId]);
  res.status(204).end();
});

// POST /seller/products/:id/variants — thêm biến thể
router.post('/seller/products/:id/variants', async (req, res) => {
  const productId = await ownProductId(req, idParam(req));
  const row = await db.queryOne(
    `INSERT INTO product_variants (product_id, sku, color, size, price, stock_quantity, is_active)
     VALUES ($1, $2, $3, $4, $5, $6, $7) RETURNING *`,
    [productId, ...readVariant(req.body)]
  );
  res.status(201).json(variantJson(row));
});

// Biến thể phải thuộc sản phẩm của shop mình
async function ownVariantId(req) {
  const row = await db.queryOne(
    `SELECT pv.variant_id FROM product_variants pv JOIN products p USING (product_id)
      WHERE pv.variant_id = $1 AND p.shop_id = $2`,
    [idParam(req, 'variantId'), req.user.shopId]
  );
  if (!row) throw notFound('Không tìm thấy biến thể trong gian hàng của bạn');
  return row.variant_id;
}

// PUT /seller/variants/:variantId — sửa SKU, màu, size, giá, tồn kho, bật/tắt
router.put('/seller/variants/:variantId', async (req, res) => {
  const variantId = await ownVariantId(req);
  const row = await db.queryOne(
    `UPDATE product_variants SET sku = $2, color = $3, size = $4, price = $5, stock_quantity = $6, is_active = $7
      WHERE variant_id = $1 RETURNING *`,
    [variantId, ...readVariant(req.body)]
  );
  res.json(variantJson(row));
});

// DELETE /seller/variants/:variantId — không xóa được biến thể cuối cùng hoặc đã có người mua
router.delete('/seller/variants/:variantId', async (req, res) => {
  const variantId = await ownVariantId(req);
  await db.query('DELETE FROM product_variants WHERE variant_id = $1', [variantId]);
  res.status(204).end();
});

module.exports = router;
