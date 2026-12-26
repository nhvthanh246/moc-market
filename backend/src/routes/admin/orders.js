// Xem toàn bộ đơn hàng trên sàn (chỉ đọc). App dùng cho các báo cáo của admin.
const express = require('express');
const { toInt, pagination } = require('../../validate');
const { loadOrders, statusFilter } = require('../order-json');

const router = express.Router();

// GET /admin/orders?status=&shopId=&page=&size=
router.get('/admin/orders', async (req, res) => {
  const { size, offset } = pagination(req.query);
  const where = ['true'];
  const params = [];
  const add = (v) => { params.push(v); return `$${params.length}`; };
  const status = statusFilter(req.query, params);
  if (status) where.push(status);
  if (req.query.shopId) where.push(`o.shop_id = ${add(toInt(req.query.shopId, 'shopId', { min: 1 }))}`);
  res.json(await loadOrders(where.join(' AND '), params, { limit: size, offset }));
});

module.exports = router;
