// Danh mục, gian hàng, sản phẩm, đánh giá — ai cũng xem được (không cần đăng nhập).
const express = require('express');
const db = require('../db');
const { notFound, badRequest } = require('../errors');
const { idParam, optionalInt, pagination } = require('../validate');
const { productJson, variantJson, withVariants, PRODUCT_SELECT } = require('./product-json');

const router = express.Router();

// GET /categories — trả về dạng cây: [{ id, name, commissionRate, children: [...] }]
router.get('/categories', async (req, res) => {
  const rows = await db.query('SELECT category_id, parent_id, name, commission_rate FROM categories ORDER BY category_id');
  const byId = new Map();
  for (const r of rows) {
    byId.set(r.category_id, {
      id: r.category_id, parentId: r.parent_id, name: r.name,
      commissionRate: r.commission_rate, children: [],
    });
  }
  const roots = [];
  for (const node of byId.values()) {
    if (node.parentId && byId.has(node.parentId)) byId.get(node.parentId).children.push(node);
    else roots.push(node);
  }
  res.json(roots);
});

// GET /carriers — đơn vị vận chuyển đang hoạt động
router.get('/carriers', async (req, res) => {
  const rows = await db.query('SELECT carrier_id, name FROM shipping_carriers WHERE is_active ORDER BY carrier_id');
  res.json(rows.map((r) => ({ id: r.carrier_id, name: r.name })));
});

// GET /shops — danh sách gian hàng đang hoạt động (để app hiện tên shop, lọc theo shop).
// Không trả email chủ shop.
router.get('/shops', async (req, res) => {
  const rows = await db.query(
    "SELECT shop_id, name, description, status FROM shops WHERE status = 'active' ORDER BY shop_id"
  );
  res.json(rows.map((s) => ({ id: s.shop_id, name: s.name, description: s.description, status: s.status })));
});

// GET /shops/:id — thông tin gian hàng đang hoạt động
router.get('/shops/:id', async (req, res) => {
  const shop = await db.queryOne(
    `SELECT s.shop_id, s.name, s.description, s.status, s.created_at,
            r.avg_rating, r.rating_count,
            (SELECT count(*) FROM products p WHERE p.shop_id = s.shop_id AND p.status = 'active') AS product_count
       FROM shops s JOIN shop_rating_stats r USING (shop_id)
      WHERE s.shop_id = $1 AND s.status = 'active'`,
    [idParam(req)]
  );
  if (!shop) throw notFound('Không tìm thấy gian hàng');
  res.json({
    id: shop.shop_id, name: shop.name, description: shop.description, status: shop.status,
    avgRating: shop.avg_rating, ratingCount: shop.rating_count,
    productCount: shop.product_count, createdAt: shop.created_at,
  });
});

// GET /products — lọc + phân trang. Chỉ sản phẩm đang bán của shop đang hoạt động.
// Mỗi sản phẩm có kèm variants (biến thể đang bán).
// ?q=&categoryId=&minPrice=&maxPrice=&minRating=&shopId=&sort=newest|price_asc|price_desc|rating&page=&size=
router.get('/products', async (req, res) => {
  const { page, size, offset } = pagination(req.query);
  const where = ["p.status = 'active'", "s.status = 'active'", 'v.min_price IS NOT NULL'];
  const params = [];
  const add = (value) => { params.push(value); return `$${params.length}`; };

  if (req.query.q) where.push(`p.name ILIKE ${add('%' + req.query.q + '%')}`);
  const categoryId = optionalInt(req.query.categoryId, 'categoryId');
  if (categoryId) {
    // Lấy cả danh mục con, cháu...
    where.push(`p.category_id IN (
      WITH RECURSIVE tree AS (
        SELECT category_id FROM categories WHERE category_id = ${add(categoryId)}
        UNION ALL
        SELECT c.category_id FROM categories c JOIN tree t ON c.parent_id = t.category_id
      ) SELECT category_id FROM tree)`);
  }
  const minPrice = optionalInt(req.query.minPrice, 'minPrice');
  if (minPrice !== null) where.push(`v.min_price >= ${add(minPrice)}`);
  const maxPrice = optionalInt(req.query.maxPrice, 'maxPrice');
  if (maxPrice !== null) where.push(`v.min_price <= ${add(maxPrice)}`);
  if (req.query.minRating) {
    const minRating = Number(req.query.minRating);
    if (Number.isNaN(minRating)) throw badRequest('minRating phải là số');
    where.push(`r.avg_rating >= ${add(minRating)}`);
  }
  const shopId = optionalInt(req.query.shopId, 'shopId');
  if (shopId) where.push(`p.shop_id = ${add(shopId)}`);

  const orderBy = {
    price_asc: 'v.min_price ASC',
    price_desc: 'v.min_price DESC',
    rating: 'r.avg_rating DESC NULLS LAST',
  }[req.query.sort] || 'p.created_at DESC, p.product_id DESC';

  const fromWhere = `${PRODUCT_SELECT} WHERE ${where.join(' AND ')}`;
  const countRow = await db.queryOne(`SELECT count(*) AS total FROM (SELECT p.product_id ${fromWhere}) x`, params);
  const rows = await db.query(
    `SELECT p.*, s.name AS shop_name, c.name AS category_name, v.*, r.avg_rating, r.rating_count
     ${fromWhere} ORDER BY ${orderBy}, p.product_id LIMIT ${add(size)} OFFSET ${add(offset)}`,
    params
  );
  // Kèm biến thể đang bán để app có giá và tồn kho mà không phải gọi chi tiết từng sản phẩm.
  const items = await withVariants(rows.map(productJson), { activeOnly: true });
  res.json({ items, page, size, total: countRow.total });
});

// GET /products/:id — chi tiết kèm biến thể và thống kê đánh giá
router.get('/products/:id', async (req, res) => {
  const id = idParam(req);
  const row = await db.queryOne(
    `SELECT p.*, s.name AS shop_name, c.name AS category_name, v.*, r.avg_rating, r.rating_count
     ${PRODUCT_SELECT}
      WHERE p.product_id = $1 AND p.status = 'active' AND s.status = 'active'`,
    [id]
  );
  if (!row) throw notFound('Không tìm thấy sản phẩm');

  const variants = await db.query(
    'SELECT * FROM product_variants WHERE product_id = $1 AND is_active ORDER BY price, variant_id', [id]
  );
  // Số lượng đánh giá theo từng mức sao: { "5": 3, "4": 1, ... }
  const stars = await db.query(
    `SELECT oi.rating, count(*) AS count FROM order_items oi
       JOIN product_variants pv USING (variant_id)
      WHERE pv.product_id = $1 AND oi.rating IS NOT NULL GROUP BY oi.rating`,
    [id]
  );
  const ratingBreakdown = { 1: 0, 2: 0, 3: 0, 4: 0, 5: 0 };
  for (const s of stars) ratingBreakdown[s.rating] = s.count;

  res.json({ ...productJson(row), variants: variants.map(variantJson), ratingBreakdown });
});

// GET /products/:id/reviews — bình luận của người đã mua
router.get('/products/:id/reviews', async (req, res) => {
  const { page, size, offset } = pagination(req.query);
  const rows = await db.query(
    `SELECT r.review_id, r.comment, r.created_at, oi.rating, oi.variant_label, a.full_name, a.username
       FROM reviews r
       JOIN order_items oi ON oi.order_id = r.order_id AND oi.variant_id = r.variant_id
       JOIN product_variants pv ON pv.variant_id = r.variant_id
       JOIN orders o ON o.order_id = r.order_id
       JOIN accounts a ON a.account_id = o.customer_id
      WHERE pv.product_id = $1
      ORDER BY r.created_at DESC, r.review_id DESC
      LIMIT $2 OFFSET $3`,
    [idParam(req), size, offset]
  );
  res.json({
    items: rows.map((r) => ({
      id: r.review_id, comment: r.comment, rating: r.rating, variantLabel: r.variant_label,
      customerName: r.full_name || r.username, createdAt: r.created_at,
    })),
    page, size,
  });
});

module.exports = router;
