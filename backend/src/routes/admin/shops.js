// Quản lý gian hàng: duyệt, tạm ngưng, đóng, mở lại.
const express = require('express');
const db = require('../../db');
const { badRequest, notFound } = require('../../errors');
const { idParam } = require('../../validate');

const router = express.Router();

// GET /admin/shops?status=pending
router.get('/admin/shops', async (req, res) => {
  const params = [];
  let where = 'true';
  if (req.query.status) {
    params.push(req.query.status);
    where = 's.status = $1';
  }
  const rows = await db.query(
    `SELECT s.*, a.username, a.email, a.full_name,
            (SELECT count(*) FROM products p WHERE p.shop_id = s.shop_id) AS product_count
       FROM shops s JOIN accounts a ON a.account_id = s.owner_id
      WHERE ${where} ORDER BY s.shop_id`,
    params
  );
  res.json(rows.map((s) => ({
    id: s.shop_id, name: s.name, description: s.description, status: s.status, createdAt: s.created_at,
    ownerEmail: s.email, productCount: s.product_count,
    owner: { id: s.owner_id, username: s.username, email: s.email, fullName: s.full_name },
  })));
});

// Chuyển trạng thái được phép: hành động → { from: [...], to }
const ACTIONS = {
  approve: { from: ['pending', 'suspended'], to: 'active', label: 'duyệt' },
  suspend: { from: ['active'], to: 'suspended', label: 'tạm ngưng' },
  close: { from: ['pending', 'active', 'suspended'], to: 'closed', label: 'đóng' },
  // Mở lại shop đã tạm ngưng hoặc đã đóng
  reopen: { from: ['suspended', 'closed'], to: 'active', label: 'mở lại' },
};

// POST /admin/shops/:id/approve | /suspend | /close | /reopen
router.post('/admin/shops/:id/:action', async (req, res, next) => {
  const action = ACTIONS[req.params.action];
  if (!action) return next();
  const shop = await db.queryOne('SELECT status FROM shops WHERE shop_id = $1', [idParam(req)]);
  if (!shop) throw notFound('Không tìm thấy gian hàng');
  if (!action.from.includes(shop.status)) {
    throw badRequest(`Không thể ${action.label} gian hàng đang ở trạng thái ${shop.status}`);
  }
  const row = await db.queryOne('UPDATE shops SET status = $2 WHERE shop_id = $1 RETURNING *', [idParam(req), action.to]);
  res.json({ id: row.shop_id, name: row.name, status: row.status });
});

module.exports = router;
