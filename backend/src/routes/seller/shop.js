// Gian hàng của người bán: đăng ký mở shop (chờ admin duyệt), xem, sửa.
const express = require('express');
const db = require('../../db');
const { notFound } = require('../../errors');
const { requireString, optionalString } = require('../../validate');
const { requireSeller } = require('../../middleware/auth');

const router = express.Router();

// ownerEmail: app tìm "shop của tôi" theo email chủ shop.
function shopJson(s) {
  return {
    id: s.shop_id, ownerId: s.owner_id, ownerEmail: s.owner_email, name: s.name,
    description: s.description, status: s.status, createdAt: s.created_at,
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

// POST /seller/shop — đăng ký mở gian hàng, trạng thái pending chờ admin duyệt
router.post('/seller/shop', async (req, res) => {
  const name = requireString(req.body, 'name', 'tên gian hàng');
  const shop = await db.queryOne(
    `INSERT INTO shops (owner_id, name, description) VALUES ($1, $2, $3) ${RETURNING}`,
    [req.user.id, name, optionalString(req.body, 'description')]
  );
  res.status(201).json(shopJson(shop));
});

// PUT /seller/shop — sửa tên, mô tả
router.put('/seller/shop', requireSeller, async (req, res) => {
  const shop = await db.queryOne(
    `UPDATE shops SET name = $2, description = $3 WHERE shop_id = $1 ${RETURNING}`,
    [req.user.shopId, requireString(req.body, 'name', 'tên gian hàng'), optionalString(req.body, 'description')]
  );
  res.json(shopJson(shop));
});

module.exports = router;
module.exports.shopJson = shopJson;
