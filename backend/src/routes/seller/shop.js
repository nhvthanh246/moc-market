// Gian hàng của người bán: đăng ký mở shop (chờ admin duyệt), xem, sửa tên.
const express = require('express');
const db = require('../../db');
const { notFound } = require('../../errors');
const { requireString } = require('../../validate');
const { requireSeller } = require('../../middleware/auth');

const router = express.Router();

// ownerEmail: app tìm "shop của tôi" theo email chủ shop.
function shopJson(s) {
  return {
    id: s.shop_id, ownerId: s.owner_id, ownerEmail: s.owner_email, name: s.shop_name,
    status: s.status, createdAt: s.created_at,
  };
}

// Thêm email chủ shop vào kết quả RETURNING
const RETURNING = 'RETURNING *, (SELECT email FROM accounts WHERE account_id = owner_id) AS owner_email';

// GET /seller/shop — gian hàng của tôi (mọi trạng thái)
router.get('/seller/shop', async (req, res) => {
  const shop = await db.queryOne(
    'SELECT s.*, a.email AS owner_email FROM shops s JOIN accounts a ON a.account_id = s.owner_id WHERE s.owner_id = $1',
    [req.user.id]
  );
  if (!shop) throw notFound('Bạn chưa có gian hàng');
  res.json(shopJson(shop));
});

// POST /seller/shop  body: { name } — đăng ký mở gian hàng, trạng thái pending chờ admin duyệt
router.post('/seller/shop', async (req, res) => {
  const name = requireString(req.body, 'name', 'tên gian hàng');
  const shop = await db.queryOne(
    `INSERT INTO shops (shop_name, owner_id) VALUES ($1, $2) ${RETURNING}`,
    [name, req.user.id]
  );
  res.status(201).json(shopJson(shop));
});

// PUT /seller/shop  body: { name } — đổi tên gian hàng
router.put('/seller/shop', requireSeller, async (req, res) => {
  const shop = await db.queryOne(
    `UPDATE shops SET shop_name = $2 WHERE shop_id = $1 ${RETURNING}`,
    [req.user.shopId, requireString(req.body, 'name', 'tên gian hàng')]
  );
  res.json(shopJson(shop));
});

module.exports = router;
module.exports.shopJson = shopJson;
