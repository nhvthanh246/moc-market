// Đơn hàng phía khách hàng: đặt hàng, xem, hủy, xác nhận đã nhận, thanh toán, đánh giá.
const express = require('express');
const db = require('../db');
const { badRequest, notFound, conflict } = require('../errors');
const { toInt, idParam, requireString, optionalString, pagination } = require('../validate');
const { requireAuth } = require('../middleware/auth');
const { loadOrders, loadOrder, assertStatusChange } = require('./order-json');

const router = express.Router();
router.use('/orders', requireAuth);

const SHIPPING_FEE = 30000; // phí ship cố định cho mỗi đơn (mỗi shop)
const PAYMENT_METHODS = ['cod', 'bank_transfer', 'e_wallet', 'card'];

// Kiểm tra đơn thuộc về khách hàng đang đăng nhập
async function findMyOrder(req) {
  const orderId = idParam(req);
  const row = await db.queryOne('SELECT order_id, status FROM orders WHERE order_id = $1 AND customer_id = $2',
    [orderId, req.user.id]);
  if (!row) throw notFound('Không tìm thấy đơn hàng');
  return row;
}

// Đọc object dạng { "<shopId>": "giá trị" }
function readShopMap(value, label) {
  if (value === undefined || value === null) return {};
  if (typeof value !== 'object' || Array.isArray(value)) throw badRequest(`${label} phải có dạng { "shopId": "..." }`);
  const result = {};
  for (const [shopId, v] of Object.entries(value)) {
    if (typeof v !== 'string') throw badRequest(`${label} phải có dạng { "shopId": "..." }`);
    if (v.trim() !== '') result[String(toInt(shopId, 'shopId', { min: 1 }))] = v.trim();
  }
  return result;
}

// POST /orders/checkout
// body: { addressId, voucherCodes: { "<shopId>": "MA" }, paymentMethods: { "<shopId>": "cod" } }
// Gọi hàm checkout() trong schema: tách đơn theo shop, trừ kho, áp voucher, xóa giỏ.
router.post('/orders/checkout', async (req, res) => {
  const addressId = toInt(req.body.addressId, 'addressId', { min: 1 });
  const voucherCodes = readShopMap(req.body.voucherCodes, 'voucherCodes');
  const paymentMethods = readShopMap(req.body.paymentMethods, 'paymentMethods');
  for (const method of Object.values(paymentMethods)) {
    if (!PAYMENT_METHODS.includes(method)) {
      throw badRequest(`Phương thức thanh toán không hợp lệ: ${method}. Chọn một trong: ${PAYMENT_METHODS.join(', ')}`);
    }
  }

  const orderIds = await db.withTransaction(async (client) => {
    // Phí ship cho từng shop có trong giỏ
    const shops = await client.query(
      `SELECT DISTINCT p.shop_id FROM carts c
         JOIN cart_items ci USING (cart_id)
         JOIN product_variants pv USING (variant_id)
         JOIN products p USING (product_id)
        WHERE c.account_id = $1`,
      [req.user.id]
    );
    const fees = {};
    for (const s of shops.rows) fees[s.shop_id] = SHIPPING_FEE;

    const created = await client.query(
      'SELECT order_id FROM checkout($1, $2, $3::jsonb, $4::jsonb) AS order_id',
      [req.user.id, addressId, JSON.stringify(voucherCodes), JSON.stringify(fees)]
    );

    // Mỗi đơn một lần thanh toán ở trạng thái pending
    const ids = created.rows.map((r) => r.order_id);
    for (const orderId of ids) {
      const { rows: [order] } = await client.query(
        'SELECT shop_id, total_amount FROM orders WHERE order_id = $1', [orderId]
      );
      if (order.total_amount > 0) {
        await client.query('INSERT INTO payments (order_id, method, amount) VALUES ($1, $2, $3)',
          [orderId, paymentMethods[order.shop_id] || 'cod', order.total_amount]);
      }
    }
    return ids;
  });

  const orders = await loadOrders('o.order_id = ANY($1)', [orderIds]);
  res.status(201).json({ orders });
});

// GET /orders?status=
router.get('/orders', async (req, res) => {
  const { size, offset } = pagination(req.query);
  const params = [req.user.id];
  let where = 'o.customer_id = $1';
  if (req.query.status) {
    params.push(req.query.status);
    where += ' AND o.status = $2';
  }
  res.json(await loadOrders(where, params, { limit: size, offset }));
});

// GET /orders/:id
router.get('/orders/:id', async (req, res) => {
  const { order_id } = await findMyOrder(req);
  res.json(await loadOrder(order_id));
});

// POST /orders/:id/cancel  body: { reason? } — chỉ khi đơn chưa giao (trigger kiểm tra)
// Trigger tự hoàn tồn kho, hoàn lượt voucher và đánh dấu thanh toán pending là failed.
router.post('/orders/:id/cancel', async (req, res) => {
  const { order_id, status } = await findMyOrder(req);
  assertStatusChange(status, 'cancelled');
  const reason = optionalString(req.body, 'reason') || 'Khách hàng hủy đơn';
  await db.query("UPDATE orders SET status = 'cancelled', cancel_reason = $2 WHERE order_id = $1", [order_id, reason]);
  res.json(await loadOrder(order_id));
});

// POST /orders/:id/complete — khách xác nhận đã nhận hàng (delivered → completed)
// Đơn COD: coi như đã thu tiền khi giao, nên đánh dấu thanh toán thành công.
router.post('/orders/:id/complete', async (req, res) => {
  const { order_id, status } = await findMyOrder(req);
  assertStatusChange(status, 'completed');
  await db.withTransaction(async (client) => {
    await client.query("UPDATE orders SET status = 'completed' WHERE order_id = $1", [order_id]);
    await client.query(
      `UPDATE payments SET status = 'succeeded', paid_at = now()
        WHERE order_id = $1 AND method = 'cod' AND status = 'pending'`,
      [order_id]
    );
  });
  res.json(await loadOrder(order_id));
});

// POST /orders/:id/pay — mô phỏng thanh toán online thành công (không có cổng thật)
router.post('/orders/:id/pay', async (req, res) => {
  const order = await findMyOrder(req);
  if (order.status === 'cancelled') throw badRequest('Đơn đã hủy, không thể thanh toán');
  const paid = await db.queryOne(
    "SELECT 1 FROM payments WHERE order_id = $1 AND status = 'succeeded'", [order.order_id]
  );
  if (paid) throw conflict('Đơn hàng đã được thanh toán');
  const updated = await db.query(
    `UPDATE payments SET status = 'succeeded', paid_at = now(), transaction_ref = 'SIM-' || payment_id
      WHERE order_id = $1 AND status = 'pending' RETURNING payment_id`,
    [order.order_id]
  );
  if (updated.length === 0) throw badRequest('Đơn hàng không có khoản thanh toán đang chờ');
  res.json(await loadOrder(order.order_id));
});

// Kiểm tra món hàng có trong đơn của mình
async function findMyItem(req) {
  const { order_id } = await findMyOrder(req);
  const variantId = idParam(req, 'variantId');
  const item = await db.queryOne('SELECT 1 FROM order_items WHERE order_id = $1 AND variant_id = $2', [order_id, variantId]);
  if (!item) throw notFound('Sản phẩm không có trong đơn hàng');
  return { orderId: order_id, variantId };
}

// POST /orders/:id/items/:variantId/rating  body: { rating: 1..5 }
// Chỉ chấm một lần, chỉ khi đơn đã hoàn thành (trigger kiểm tra).
router.post('/orders/:id/items/:variantId/rating', async (req, res) => {
  const { orderId, variantId } = await findMyItem(req);
  const rating = toInt(req.body.rating, 'Số sao', { min: 1 });
  if (rating > 5) throw badRequest('Số sao phải từ 1 đến 5');
  await db.query('UPDATE order_items SET rating = $3 WHERE order_id = $1 AND variant_id = $2', [orderId, variantId, rating]);
  res.json({ orderId, variantId, rating });
});

// POST /orders/:id/items/:variantId/reviews  body: { comment } — viết được nhiều lần
router.post('/orders/:id/items/:variantId/reviews', async (req, res) => {
  const { orderId, variantId } = await findMyItem(req);
  const comment = requireString(req.body, 'comment', 'nội dung bình luận');
  const row = await db.queryOne(
    'INSERT INTO reviews (order_id, variant_id, comment) VALUES ($1, $2, $3) RETURNING review_id, created_at',
    [orderId, variantId, comment]
  );
  res.status(201).json({ id: row.review_id, orderId, variantId, comment, createdAt: row.created_at });
});

// GET /reviews?productIds=1,2,3 — bình luận (công khai) kèm orderId/variantId/productId,
// để app gắn bình luận vào cả trang sản phẩm lẫn từng món trong đơn.
// Không truyền productIds: trả 200 bình luận mới nhất trên sàn.
router.get('/reviews', async (req, res) => {
  const params = [];
  let where = 'true';
  if (req.query.productIds) {
    const ids = String(req.query.productIds).split(',').map((s) => toInt(s.trim(), 'productIds', { min: 1 }));
    params.push(ids);
    where = 'pv.product_id = ANY($1)';
  }
  const rows = await db.query(
    `SELECT r.review_id, r.order_id, r.variant_id, pv.product_id, r.comment, r.created_at,
            oi.rating, oi.variant_label, a.full_name, a.username
       FROM reviews r
       JOIN order_items oi ON oi.order_id = r.order_id AND oi.variant_id = r.variant_id
       JOIN product_variants pv ON pv.variant_id = r.variant_id
       JOIN orders o ON o.order_id = r.order_id
       JOIN accounts a ON a.account_id = o.customer_id
      WHERE ${where}
      ORDER BY r.created_at DESC, r.review_id DESC
      LIMIT 200`,
    params
  );
  res.json(rows.map((r) => ({
    id: r.review_id, orderId: r.order_id, productId: r.product_id, variantId: r.variant_id,
    comment: r.comment, rating: r.rating, variantLabel: r.variant_label,
    customerName: r.full_name || r.username, createdAt: r.created_at,
  })));
});

module.exports = router;
