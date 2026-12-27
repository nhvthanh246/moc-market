// Đơn hàng phía khách hàng: đặt hàng, xem, hủy, xác nhận đã nhận, thanh toán, đánh giá.
const express = require('express');
const db = require('../db');
const { badRequest, notFound, conflict } = require('../errors');
const { toInt, idParam, requireString, pagination } = require('../validate');
const { requireAuth } = require('../middleware/auth');
const { paymentMethodToDb } = require('../status');
const { loadOrders, loadOrder, statusFilter, assertStatusChange, changeStatus } = require('./order-json');
const { REVIEW_SELECT, reviewJson } = require('./catalog');

const router = express.Router();
router.use('/orders', requireAuth);

const SHIPPING_FEE = 30000; // phí ship cố định cho mỗi đơn (mỗi shop)

// Kiểm tra đơn thuộc về khách hàng đang đăng nhập
async function findMyOrder(req) {
  const row = await db.queryOne(
    'SELECT order_id, order_status FROM orders WHERE order_id = $1 AND customer_id = $2',
    [idParam(req), req.user.id]
  );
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
// body: { addressId: "<address_name>" | null (null = địa chỉ mặc định),
//         voucherCodes: { "<shopId>": "MA" }, paymentMethods: { "<shopId>": "cod" } }
// Một transaction: lấy các shop có trong giỏ (theo shop_id tăng dần) rồi gọi fn_place_order cho
// từng shop (tạo đơn, chép món, trừ kho, áp voucher, tạo thanh toán pending, xóa món khỏi giỏ).
// Lỗi ở bất kỳ shop nào → ROLLBACK, không còn đơn dở dang.
router.post('/orders/checkout', async (req, res) => {
  const { addressId } = req.body;
  if (addressId !== undefined && addressId !== null && typeof addressId !== 'string') {
    throw badRequest('addressId phải là chuỗi địa chỉ (hoặc null để dùng địa chỉ mặc định)');
  }
  const address = addressId && addressId.trim() !== '' ? addressId.trim() : null;
  const voucherCodes = readShopMap(req.body.voucherCodes, 'voucherCodes');
  const paymentMethods = readShopMap(req.body.paymentMethods, 'paymentMethods');
  const dbMethods = Object.fromEntries(
    Object.entries(paymentMethods).map(([shopId, method]) => [shopId, paymentMethodToDb(method)])
  );

  const orderIds = await db.withTransaction(async (client) => {
    const { rows: shops } = await client.query(
      `SELECT DISTINCT p.shop_id
         FROM carts c
         JOIN cart_items ci ON ci.cart_id = c.cart_id
         JOIN variants v ON v.variant_id = ci.variant_id
         JOIN products p ON p.product_id = v.product_id
        WHERE c.customer_id = $1
        ORDER BY p.shop_id`,
      [req.user.id]
    );
    if (shops.length === 0) throw badRequest('Giỏ hàng trống');

    const ids = [];
    for (const { shop_id: shopId } of shops) {
      const voucher = voucherCodes[shopId] ? voucherCodes[shopId].toUpperCase() : null;
      const { rows: [created] } = await client.query(
        `SELECT fn_place_order($1::int, $2::int, $3::varchar, $4::varchar, $5::varchar, $6::numeric) AS order_id`,
        [req.user.id, shopId, address, voucher, dbMethods[shopId] || 'COD', SHIPPING_FEE]
      );
      ids.push(created.order_id);
    }
    return ids;
  });

  const orders = await loadOrders('o.order_id = ANY($1::int[])', [orderIds]);
  orders.sort((a, b) => a.id - b.id);
  res.status(201).json({ orders });
});

// GET /orders?status=pending|confirmed|shipping|delivered|completed|cancelled|failed
router.get('/orders', async (req, res) => {
  const { size, offset } = pagination(req.query);
  const params = [req.user.id];
  const where = ['o.customer_id = $1'];
  const status = statusFilter(req.query, params);
  if (status) where.push(status);
  res.json(await loadOrders(where.join(' AND '), params, { limit: size, offset }));
});

// GET /orders/:id
router.get('/orders/:id', async (req, res) => {
  const { order_id } = await findMyOrder(req);
  res.json(await loadOrder(order_id));
});

// POST /orders/:id/cancel — chỉ khi đơn chưa bàn giao vận chuyển (trigger kiểm tra).
// Trigger tự hoàn tồn kho và hoàn lượt voucher. (Lý do hủy nếu gửi lên sẽ bị bỏ qua.)
router.post('/orders/:id/cancel', async (req, res) => {
  const { order_id, order_status } = await findMyOrder(req);
  assertStatusChange(order_status, 'cancelled');
  await changeStatus(order_id, 'cancelled');
  res.json(await loadOrder(order_id));
});

// POST /orders/:id/complete — khách xác nhận đã nhận hàng (Delivered → Completed).
// Đơn chỉ hoàn thành khi đã có thanh toán thành công: đơn COD còn chờ thu tiền thì
// ghi nhận đã thu (success) trước, trong cùng transaction.
router.post('/orders/:id/complete', async (req, res) => {
  const { order_id, order_status } = await findMyOrder(req);
  assertStatusChange(order_status, 'completed');
  await db.withTransaction(async (client) => {
    if (order_status === 'Delivered') {
      await client.query(
        "UPDATE payments SET status = 'success' WHERE order_id = $1 AND method = 'COD' AND status = 'pending'",
        [order_id]
      );
    }
    await client.query("UPDATE orders SET order_status = 'Completed' WHERE order_id = $1", [order_id]);
  });
  res.json(await loadOrder(order_id));
});

// POST /orders/:id/pay — mô phỏng thanh toán online thành công (không có cổng thật)
router.post('/orders/:id/pay', async (req, res) => {
  const order = await findMyOrder(req);
  const paid = await db.queryOne(
    "SELECT 1 FROM payments WHERE order_id = $1 AND status = 'success'", [order.order_id]
  );
  if (paid) throw conflict('Đơn hàng đã được thanh toán');
  const updated = await db.query(
    "UPDATE payments SET status = 'success' WHERE order_id = $1 AND status = 'pending' RETURNING payment_id",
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

// POST /orders/:id/items/:variantId/rating  body: { rating: 1..5 } (nhận cả { stars })
// Gọi fn_review_item. Chỉ chấm một lần, chỉ khi đơn đã hoàn thành (trigger kiểm tra).
router.post('/orders/:id/items/:variantId/rating', async (req, res) => {
  const { orderId, variantId } = await findMyItem(req);
  const stars = toInt(req.body.rating ?? req.body.stars, 'Số sao', { min: 1 });
  if (stars > 5) throw badRequest('Số sao phải từ 1 đến 5');
  await db.query('SELECT fn_review_item($1::int, $2::int, $3::int, $4::int, NULL)',
    [req.user.id, orderId, variantId, stars]);
  res.json({ orderId, variantId, rating: stars });
});

// POST /orders/:id/items/:variantId/reviews  body: { comment } — gọi fn_review_item, viết được nhiều lần
router.post('/orders/:id/items/:variantId/reviews', async (req, res) => {
  const { orderId, variantId } = await findMyItem(req);
  const comment = requireString(req.body, 'comment', 'nội dung bình luận');
  const row = await db.withTransaction(async (client) => {
    await client.query('SELECT fn_review_item($1::int, $2::int, $3::int, NULL, $4::text)',
      [req.user.id, orderId, variantId, comment]);
    const { rows: [review] } = await client.query(
      `${REVIEW_SELECT} WHERE r.order_id = $1 AND r.variant_id = $2 ORDER BY r.created_at DESC LIMIT 1`,
      [orderId, variantId]
    );
    return review;
  });
  res.status(201).json(reviewJson(row));
});

module.exports = router;
