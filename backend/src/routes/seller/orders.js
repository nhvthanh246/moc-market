// Xử lý đơn hàng của gian hàng mình: xác nhận → bàn giao vận chuyển → đã giao; hoặc từ chối.
// Trình tự trạng thái hợp lệ do trigger orders_check_status trong schema kiểm tra.
const express = require('express');
const db = require('../../db');
const { notFound, badRequest } = require('../../errors');
const { idParam, toInt, requireString, pagination } = require('../../validate');
const { requireSeller } = require('../../middleware/auth');
const { loadOrders, loadOrder, assertStatusChange } = require('../order-json');

const router = express.Router();
router.use('/seller/orders', requireSeller);

// newStatus: trạng thái muốn chuyển sang (để báo lỗi nếu đơn đã ở trạng thái đó)
async function findShopOrder(req, newStatus) {
  const row = await db.queryOne('SELECT order_id, status FROM orders WHERE order_id = $1 AND shop_id = $2',
    [idParam(req), req.user.shopId]);
  if (!row) throw notFound('Không tìm thấy đơn hàng của gian hàng');
  if (newStatus) assertStatusChange(row.status, newStatus);
  return row.order_id;
}

// GET /seller/orders?status=pending
router.get('/seller/orders', async (req, res) => {
  const { size, offset } = pagination(req.query);
  const params = [req.user.shopId];
  let where = 'o.shop_id = $1';
  if (req.query.status) {
    params.push(req.query.status);
    where += ' AND o.status = $2';
  }
  res.json(await loadOrders(where, params, { limit: size, offset }));
});

// GET /seller/orders/:id
router.get('/seller/orders/:id', async (req, res) => {
  res.json(await loadOrder(await findShopOrder(req)));
});

// POST /seller/orders/:id/confirm — pending → confirmed
router.post('/seller/orders/:id/confirm', async (req, res) => {
  const orderId = await findShopOrder(req, 'confirmed');
  await db.query("UPDATE orders SET status = 'confirmed' WHERE order_id = $1", [orderId]);
  res.json(await loadOrder(orderId));
});

// POST /seller/orders/:id/reject  body: { reason } — từ chối (hủy) đơn chưa giao
router.post('/seller/orders/:id/reject', async (req, res) => {
  const orderId = await findShopOrder(req, 'cancelled');
  const reason = requireString(req.body, 'reason', 'lý do từ chối');
  await db.query("UPDATE orders SET status = 'cancelled', cancel_reason = $2 WHERE order_id = $1",
    [orderId, 'Người bán từ chối: ' + reason]);
  res.json(await loadOrder(orderId));
});

// POST /seller/orders/:id/ship  body: { carrierId, trackingCode } — tạo vận đơn, confirmed → shipping
router.post('/seller/orders/:id/ship', async (req, res) => {
  const orderId = await findShopOrder(req, 'shipping');
  const carrierId = toInt(req.body.carrierId, 'Đơn vị vận chuyển', { min: 1 });
  const trackingCode = requireString(req.body, 'trackingCode', 'mã vận đơn');

  const carrier = await db.queryOne('SELECT is_active FROM shipping_carriers WHERE carrier_id = $1', [carrierId]);
  if (!carrier || !carrier.is_active) throw badRequest('Đơn vị vận chuyển không tồn tại hoặc đã ngừng hoạt động');

  await db.withTransaction(async (client) => {
    await client.query('INSERT INTO shipments (order_id, carrier_id, tracking_code) VALUES ($1, $2, $3)',
      [orderId, carrierId, trackingCode]);
    await client.query("UPDATE orders SET status = 'shipping' WHERE order_id = $1", [orderId]);
  });
  res.json(await loadOrder(orderId));
});

// POST /seller/orders/:id/deliver — shipping → delivered (giao thành công)
router.post('/seller/orders/:id/deliver', async (req, res) => {
  const orderId = await findShopOrder(req, 'delivered');
  await db.withTransaction(async (client) => {
    await client.query("UPDATE orders SET status = 'delivered' WHERE order_id = $1", [orderId]);
    await client.query('UPDATE shipments SET delivered_at = now() WHERE order_id = $1', [orderId]);
  });
  res.json(await loadOrder(orderId));
});

module.exports = router;
