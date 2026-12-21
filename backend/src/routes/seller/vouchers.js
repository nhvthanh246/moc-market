// Voucher của gian hàng mình (shop_id = shop của người bán).
const express = require('express');
const db = require('../../db');
const { notFound } = require('../../errors');
const { idParam } = require('../../validate');
const { requireSeller } = require('../../middleware/auth');
const { voucherJson } = require('../vouchers');
const { readVoucherBody, VOUCHER_COLUMNS } = require('../voucher-body');

const router = express.Router();
router.use('/seller/vouchers', requireSeller);

// GET /seller/vouchers
router.get('/seller/vouchers', async (req, res) => {
  const rows = await db.query('SELECT * FROM vouchers WHERE shop_id = $1 ORDER BY voucher_id DESC', [req.user.shopId]);
  res.json(rows.map(voucherJson));
});

// POST /seller/vouchers
router.post('/seller/vouchers', async (req, res) => {
  const row = await db.queryOne(
    `INSERT INTO vouchers (shop_id, ${VOUCHER_COLUMNS})
     VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11) RETURNING *`,
    [req.user.shopId, ...readVoucherBody(req.body)]
  );
  res.status(201).json(voucherJson(row));
});

// PUT /seller/vouchers/:id
router.put('/seller/vouchers/:id', async (req, res) => {
  const row = await db.queryOne(
    `UPDATE vouchers SET (${VOUCHER_COLUMNS}) = ($3, $4, $5, $6, $7, $8, $9, $10, $11, $12)
      WHERE voucher_id = $1 AND shop_id = $2 RETURNING *`,
    [idParam(req), req.user.shopId, ...readVoucherBody(req.body)]
  );
  if (!row) throw notFound('Không tìm thấy voucher của gian hàng');
  res.json(voucherJson(row));
});

// DELETE /seller/vouchers/:id — voucher đã được dùng trong đơn thì không xóa được
router.delete('/seller/vouchers/:id', async (req, res) => {
  const row = await db.queryOne('DELETE FROM vouchers WHERE voucher_id = $1 AND shop_id = $2 RETURNING voucher_id',
    [idParam(req), req.user.shopId]);
  if (!row) throw notFound('Không tìm thấy voucher của gian hàng');
  res.status(204).end();
});

module.exports = router;
