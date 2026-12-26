// Xử lý đơn hàng của gian hàng mình:
// xác nhận → bàn giao vận chuyển (bắt buộc đơn vị vận chuyển + mã vận đơn) → đã giao / giao thất bại;
// hoặc từ chối (hủy) khi chưa bàn giao. Trình tự trạng thái do trigger trg_order_status_transition kiểm tra.
const express = require('express');
const db = require('../../db');
const { notFound, badRequest } = require('../../errors');
const { idParam, toInt, requireString, pagination } = require('../../validate');
const { requireSeller } = require('../../middleware/auth');
const { loadOrders, loadOrder, statusFilter, assertStatusChange, changeStatus } = require('../order-json');

const router = express.Router();
router.use('/seller/orders', requireSeller);

// newStatus: trạng thái (mã API) muốn chuyển sang, để báo lỗi nếu đơn đã ở trạng thái đó
async function findShopOrder(req, newStatus) {
  const row = await db.queryOne('SELECT order_id, order_status FROM orders WHERE order_id = $1 AND shop_id = $2',
    [idParam(req), req.user.shopId]);
  if (!row) throw notFound('Không tìm thấy đơn hàng của gian hàng');
  if (newStatus) assertStatusChange(row.order_status, newStatus);
  return row.order_id;
}

// GET /seller/orders?status=pending
router.get('/seller/orders', async (req, res) => {
  const { size, offset } = pagination(req.query);
  const params = [req.user.shopId];
  const where = ['o.shop_id = $1'];
  const status = statusFilter(req.query, params);
  if (status) where.push(status);
  res.json(await loadOrders(where.join(' AND '), params, { limit: size, offset }));
});

// GET /seller/orders/:id
router.get('/seller/orders/:id', async (req, res) => {
  res.json(await loadOrder(await findShopOrder(req)));
});

// POST /seller/orders/:id/confirm — Pending confirmation → Confirmed
router.post('/seller/orders/:id/confirm', async (req, res) => {
  const orderId = await findShopOrder(req, 'confirmed');
  await changeStatus(orderId, 'confirmed');
  res.json(await loadOrder(orderId));
});

// POST /seller/orders/:id/reject — từ chối (hủy) đơn chưa bàn giao vận chuyển → Canceled.
// (Lý do nếu gửi lên sẽ bị bỏ qua.) Trigger tự hoàn kho và lượt voucher.
router.post('/seller/orders/:id/reject', async (req, res) => {
  const orderId = await findShopOrder(req, 'cancelled');
  await changeStatus(orderId, 'cancelled');
  res.json(await loadOrder(orderId));
});

// POST /seller/orders/:id/ship  body: { carrierId, trackingCode } — Confirmed → In Transit.
// Gán đơn vị vận chuyển, mã vận đơn (duy nhất) và trạng thái trong MỘT câu UPDATE.
router.post('/seller/orders/:id/ship', async (req, res) => {
  const orderId = await findShopOrder(req, 'shipping');
  const carrierId = toInt(req.body.carrierId, 'Đơn vị vận chuyển', { min: 1 });
  const trackingCode = requireString(req.body, 'trackingCode', 'mã vận đơn');

  const carrier = await db.queryOne('SELECT 1 FROM shipments WHERE shipment_id = $1', [carrierId]);
  if (!carrier) throw badRequest('Đơn vị vận chuyển không tồn tại');

  await db.query(
    "UPDATE orders SET shipment_id = $2, tracking_code = $3, order_status = 'In Transit' WHERE order_id = $1",
    [orderId, carrierId, trackingCode]
  );
  res.json(await loadOrder(orderId));
});

// POST /seller/orders/:id/deliver — In Transit → Delivered (giao thành công)
router.post('/seller/orders/:id/deliver', async (req, res) => {
  const orderId = await findShopOrder(req, 'delivered');
  await changeStatus(orderId, 'delivered');
  res.json(await loadOrder(orderId));
});

// POST /seller/orders/:id/fail — In Transit → Failed (giao hàng thất bại).
// Trigger tự hoàn tồn kho; khoản thanh toán còn chờ (COD chưa thu) được đánh dấu thất bại.
router.post('/seller/orders/:id/fail', async (req, res) => {
  const orderId = await findShopOrder(req, 'failed');
  await changeStatus(orderId, 'failed');
  res.json(await loadOrder(orderId));
});

module.exports = router;
