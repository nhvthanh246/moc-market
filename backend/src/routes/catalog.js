// Danh mục, gian hàng, sản phẩm, đánh giá, đơn vị vận chuyển — ai cũng xem được (không cần đăng nhập).
const express = require('express');
const db = require('../db');
const { notFound, badRequest } = require('../errors');
const { idParam, optionalInt, toInt, pagination } = require('../validate');
const { productJson, variantJson, withVariants } = require('./product-json');

const router = express.Router();

// GET /categories — trả về dạng cây: [{ id, parentId, name, commissionRate, children: [...] }]
router.get('/categories', async (req, res) => {
  const rows = await db.query(
    'SELECT category_id, parent_category_id, category_name, commission_rate FROM categories ORDER BY category_id'
  );
  const byId = new Map();
  for (const r of rows) {
    byId.set(r.category_id, {
      id: r.category_id, parentId: r.parent_category_id, name: r.category_name,
      commissionRate: Number(r.commission_rate), children: [],
    });
  }
  const roots = [];
  for (const node of byId.values()) {
    if (node.parentId && byId.has(node.parentId)) byId.get(node.parentId).children.push(node);
    else roots.push(node);
  }
  res.json(roots);
});

// GET /carriers — đơn vị vận chuyển (bảng shipments)
router.get('/carriers', async (req, res) => {
  const rows = await db.query('SELECT shipment_id, shipment_name FROM shipments ORDER BY shipment_id');
  res.json(rows.map((r) => ({ id: r.shipment_id, name: r.shipment_name })));
});

// GET /shops — danh sách gian hàng đang hoạt động. Không trả email chủ shop.
router.get('/shops', async (req, res) => {
  const rows = await db.query(
    "SELECT shop_id, shop_name, status FROM shops WHERE status = 'active' ORDER BY shop_id"
  );
  res.json(rows.map((s) => ({ id: s.shop_id, name: s.shop_name, status: s.status })));
});

// GET /shops/:id — thông tin gian hàng đang hoạt động, điểm đánh giá từ view v_shop_rating
router.get('/shops/:id', async (req, res) => {
  const shop = await db.queryOne(
    `SELECT s.shop_id, s.shop_name, s.status, s.created_at, r.avg_rating, r.rating_count,
            (SELECT COUNT(*) FROM products p WHERE p.shop_id = s.shop_id AND p.status = 'active') AS product_count
       FROM shops s JOIN v_shop_rating r ON r.shop_id = s.shop_id
      WHERE s.shop_id = $1 AND s.status = 'active'`,
    [idParam(req)]
  );
  if (!shop) throw notFound('Không tìm thấy gian hàng');
  res.json({
    id: shop.shop_id, name: shop.shop_name, status: shop.status,
    avgRating: shop.avg_rating, ratingCount: shop.rating_count,
    productCount: shop.product_count, createdAt: shop.created_at,
  });
});

// Sắp xếp kết quả tìm kiếm. Mặc định giống fn_search_products: bán chạy trước.
const SORTS = {
  best_selling: 'sold_count DESC, product_id ASC',
  newest: 'created_at DESC, product_id DESC',
  price_asc: 'min_price ASC, product_id ASC',
  price_desc: 'max_price DESC, product_id ASC',
  rating: 'avg_rating DESC NULLS LAST, product_id ASC',
};

function optionalNumber(value, label) {
  if (value === undefined || value === null || value === '') return null;
  const n = Number(value);
  if (Number.isNaN(n)) throw badRequest(`${label} phải là số`);
  return n;
}

// GET /products?q=&categoryId=&minPrice=&maxPrice=&minRating=&shopId=&sort=&page=&size=
// Tìm kiếm bằng hàm fn_search_products (từ khóa, cây danh mục, khoảng giá biến thể, sao tối thiểu);
// lọc theo shop, sắp xếp và phân trang làm thêm ở backend. Mỗi sản phẩm kèm danh sách biến thể.
router.get('/products', async (req, res) => {
  const { page, size, offset } = pagination(req.query);
  const keyword = typeof req.query.q === 'string' && req.query.q.trim() !== '' ? req.query.q.trim() : null;
  const categoryId = optionalInt(req.query.categoryId, 'categoryId');
  const minPrice = optionalNumber(req.query.minPrice, 'minPrice');
  const maxPrice = optionalNumber(req.query.maxPrice, 'maxPrice');
  const minRating = optionalNumber(req.query.minRating, 'minRating');
  const shopId = optionalInt(req.query.shopId, 'shopId');
  const orderBy = SORTS[req.query.sort || 'best_selling'];
  if (!orderBy) throw badRequest(`sort phải là một trong: ${Object.keys(SORTS).join(', ')}`);

  const rows = await db.query(
    `SELECT *, COUNT(*) OVER () AS total_count
       FROM fn_search_products($1::varchar, $2::int, $3::numeric, $4::numeric, $5::numeric)
      WHERE ($6::int IS NULL OR shop_id = $6)
      ORDER BY ${orderBy}
      LIMIT $7 OFFSET $8`,
    [keyword, categoryId, minPrice, maxPrice, minRating, shopId, size, offset]
  );
  let total = rows.length > 0 ? rows[0].total_count : 0;
  if (rows.length === 0 && offset > 0) {
    // Trang vượt quá cuối danh sách: vẫn trả tổng số đúng
    const count = await db.queryOne(
      `SELECT COUNT(*) AS total FROM fn_search_products($1::varchar, $2::int, $3::numeric, $4::numeric, $5::numeric)
        WHERE ($6::int IS NULL OR shop_id = $6)`,
      [keyword, categoryId, minPrice, maxPrice, minRating, shopId]
    );
    total = count.total;
  }
  const items = await withVariants(rows.map(productJson));
  res.json({ items, page, size, total });
});

// GET /products/:id — chi tiết (view v_product_listing) kèm biến thể và thống kê đánh giá
router.get('/products/:id', async (req, res) => {
  const id = idParam(req);
  const row = await db.queryOne('SELECT * FROM v_product_listing WHERE product_id = $1', [id]);
  if (!row) throw notFound('Không tìm thấy sản phẩm');

  const variants = await db.query(
    'SELECT * FROM variants WHERE product_id = $1 ORDER BY unit_price, variant_id', [id]
  );
  // Số lượng đánh giá theo từng mức sao: { "5": 3, "4": 1, ... }
  const stars = await db.query(
    `SELECT oi.rating, COUNT(*) AS count FROM order_items oi
       JOIN variants v ON v.variant_id = oi.variant_id
      WHERE v.product_id = $1 AND oi.rating IS NOT NULL GROUP BY oi.rating`,
    [id]
  );
  const ratingBreakdown = { 1: 0, 2: 0, 3: 0, 4: 0, 5: 0 };
  for (const s of stars) ratingBreakdown[s.rating] = s.count;

  res.json({ ...productJson(row), variants: variants.map(variantJson), ratingBreakdown });
});

// Bình luận kèm số sao của món đó. Bảng reviews không có cột id (khóa chính là
// order_id + variant_id + created_at) nên id = thời điểm bình luận tính bằng micro giây.
const REVIEW_SELECT = `
  SELECT (EXTRACT(EPOCH FROM r.created_at) * 1000000)::BIGINT AS review_id,
         r.order_id, r.variant_id, v.product_id, r.comment, r.created_at,
         oi.rating, v.type AS variant_label, a.full_name, a.username
    FROM reviews r
    JOIN order_items oi ON oi.order_id = r.order_id AND oi.variant_id = r.variant_id
    JOIN variants v ON v.variant_id = r.variant_id
    JOIN orders o ON o.order_id = r.order_id
    JOIN accounts a ON a.account_id = o.customer_id`;

function reviewJson(r) {
  return {
    id: r.review_id, orderId: r.order_id, productId: r.product_id, variantId: r.variant_id,
    comment: r.comment, rating: r.rating, variantLabel: r.variant_label,
    customerName: r.full_name || r.username, createdAt: r.created_at,
  };
}

// GET /products/:id/reviews — bình luận của người đã mua
router.get('/products/:id/reviews', async (req, res) => {
  const { page, size, offset } = pagination(req.query);
  const rows = await db.query(
    `${REVIEW_SELECT}
      WHERE v.product_id = $1
      ORDER BY r.created_at DESC, r.order_id DESC
      LIMIT $2 OFFSET $3`,
    [idParam(req), size, offset]
  );
  res.json({ items: rows.map(reviewJson), page, size });
});

// GET /reviews?productIds=1,2,3 — bình luận (công khai) kèm orderId/variantId/productId,
// để app gắn bình luận vào cả trang sản phẩm lẫn từng món trong đơn.
// Không truyền productIds: trả 200 bình luận mới nhất trên sàn.
router.get('/reviews', async (req, res) => {
  const params = [];
  let where = 'TRUE';
  if (req.query.productIds) {
    const ids = String(req.query.productIds).split(',').map((s) => toInt(s.trim(), 'productIds', { min: 1 }));
    params.push(ids);
    where = 'v.product_id = ANY($1::int[])';
  }
  const rows = await db.query(
    `${REVIEW_SELECT}
      WHERE ${where}
      ORDER BY r.created_at DESC, r.order_id DESC
      LIMIT 200`,
    params
  );
  res.json(rows.map(reviewJson));
});

module.exports = router;
module.exports.REVIEW_SELECT = REVIEW_SELECT;
module.exports.reviewJson = reviewJson;
