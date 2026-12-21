// Voucher toàn sàn (shop_id = NULL).
const express = require('express');
const db = require('../../db');
const { notFound } = require('../../errors');
const { idParam } = require('../../validate');
const { voucherJson } = require('../vouchers');
const { readVoucherBody, VOUCHER_COLUMNS } = require('../voucher-body');

const router = express.Router();

// GET /admin/vouchers
router.get('/admin/vouchers', async (req, res) => {
  const rows = await db.query('SELECT * FROM vouchers WHERE shop_id IS NULL ORDER BY voucher_id DESC');
  res.json(rows.map(voucherJson));
});

// POST /admin/vouchers
router.post('/admin/vouchers', async (req, res) => {
  const row = await db.queryOne(
    `INSERT INTO vouchers (${VOUCHER_COLUMNS}) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10) RETURNING *`,
    readVoucherBody(req.body)
  );
  res.status(201).json(voucherJson(row));
});

// PUT /admin/vouchers/:id
router.put('/admin/vouchers/:id', async (req, res) => {
  const row = await db.queryOne(
    `UPDATE vouchers SET (${VOUCHER_COLUMNS}) = ($2, $3, $4, $5, $6, $7, $8, $9, $10, $11)
      WHERE voucher_id = $1 AND shop_id IS NULL RETURNING *`,
    [idParam(req), ...readVoucherBody(req.body)]
  );
  if (!row) throw notFound('Không tìm thấy voucher toàn sàn');
  res.json(voucherJson(row));
});

// DELETE /admin/vouchers/:id
router.delete('/admin/vouchers/:id', async (req, res) => {
  const row = await db.queryOne('DELETE FROM vouchers WHERE voucher_id = $1 AND shop_id IS NULL RETURNING voucher_id', [idParam(req)]);
  if (!row) throw notFound('Không tìm thấy voucher toàn sàn');
  res.status(204).end();
});

module.exports = router;
