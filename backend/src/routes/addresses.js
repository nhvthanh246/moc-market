// Sổ địa chỉ của khách hàng. Quy tắc "đúng một địa chỉ mặc định" do trigger trong schema đảm bảo.
const express = require('express');
const db = require('../db');
const { notFound } = require('../errors');
const { requireString, idParam } = require('../validate');
const { requireAuth } = require('../middleware/auth');

const router = express.Router();
router.use('/addresses', requireAuth);

function addressJson(r) {
  return {
    id: r.address_id,
    label: r.label,
    recipientName: r.recipient_name,
    recipientPhone: r.recipient_phone,
    addressLine: r.address_line,
    isDefault: r.is_default,
  };
}

function readBody(body) {
  return [
    requireString(body, 'label', 'nhãn địa chỉ (vd: Nhà riêng)'),
    requireString(body, 'recipientName', 'tên người nhận'),
    requireString(body, 'recipientPhone', 'số điện thoại người nhận'),
    requireString(body, 'addressLine', 'địa chỉ'),
  ];
}

// GET /addresses
router.get('/addresses', async (req, res) => {
  const rows = await db.query(
    'SELECT * FROM addresses WHERE account_id = $1 ORDER BY is_default DESC, address_id', [req.user.id]
  );
  res.json(rows.map(addressJson));
});

// POST /addresses — địa chỉ đầu tiên tự động là mặc định
router.post('/addresses', async (req, res) => {
  const row = await db.queryOne(
    `INSERT INTO addresses (account_id, label, recipient_name, recipient_phone, address_line, is_default)
     VALUES ($1, $2, $3, $4, $5, $6) RETURNING *`,
    [req.user.id, ...readBody(req.body), req.body.isDefault === true]
  );
  res.status(201).json(addressJson(row));
});

// PUT /addresses/:id
router.put('/addresses/:id', async (req, res) => {
  const row = await db.queryOne(
    `UPDATE addresses SET label = $3, recipient_name = $4, recipient_phone = $5, address_line = $6
      WHERE address_id = $1 AND account_id = $2 RETURNING *`,
    [idParam(req), req.user.id, ...readBody(req.body)]
  );
  if (!row) throw notFound('Không tìm thấy địa chỉ');
  res.json(addressJson(row));
});

// POST /addresses/:id/default — đặt làm địa chỉ mặc định
router.post('/addresses/:id/default', async (req, res) => {
  const row = await db.queryOne(
    'UPDATE addresses SET is_default = true WHERE address_id = $1 AND account_id = $2 RETURNING *',
    [idParam(req), req.user.id]
  );
  if (!row) throw notFound('Không tìm thấy địa chỉ');
  res.json(addressJson(row));
});

// DELETE /addresses/:id — xóa địa chỉ mặc định thì địa chỉ khác tự thành mặc định
router.delete('/addresses/:id', async (req, res) => {
  const row = await db.queryOne(
    'DELETE FROM addresses WHERE address_id = $1 AND account_id = $2 RETURNING address_id',
    [idParam(req), req.user.id]
  );
  if (!row) throw notFound('Không tìm thấy địa chỉ');
  res.status(204).end();
});

module.exports = router;
