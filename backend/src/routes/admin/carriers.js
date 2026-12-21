// Đơn vị vận chuyển (GHN, GHTK, Viettel Post...).
const express = require('express');
const db = require('../../db');
const { notFound } = require('../../errors');
const { requireString, idParam } = require('../../validate');

const router = express.Router();

const carrierJson = (c) => ({ id: c.carrier_id, name: c.name, isActive: c.is_active });

// GET /admin/carriers — cả đơn vị đã ngừng
router.get('/admin/carriers', async (req, res) => {
  const rows = await db.query('SELECT * FROM shipping_carriers ORDER BY carrier_id');
  res.json(rows.map(carrierJson));
});

// POST /admin/carriers  body: { name, isActive? }
router.post('/admin/carriers', async (req, res) => {
  const row = await db.queryOne('INSERT INTO shipping_carriers (name, is_active) VALUES ($1, $2) RETURNING *',
    [requireString(req.body, 'name', 'tên đơn vị vận chuyển'), req.body.isActive !== false]);
  res.status(201).json(carrierJson(row));
});

// PUT /admin/carriers/:id  body: { name, isActive }
router.put('/admin/carriers/:id', async (req, res) => {
  const row = await db.queryOne('UPDATE shipping_carriers SET name = $2, is_active = $3 WHERE carrier_id = $1 RETURNING *',
    [idParam(req), requireString(req.body, 'name', 'tên đơn vị vận chuyển'), req.body.isActive !== false]);
  if (!row) throw notFound('Không tìm thấy đơn vị vận chuyển');
  res.json(carrierJson(row));
});

// DELETE /admin/carriers/:id — đã có vận đơn thì không xóa được (hãy tắt isActive)
router.delete('/admin/carriers/:id', async (req, res) => {
  const row = await db.queryOne('DELETE FROM shipping_carriers WHERE carrier_id = $1 RETURNING carrier_id', [idParam(req)]);
  if (!row) throw notFound('Không tìm thấy đơn vị vận chuyển');
  res.status(204).end();
});

module.exports = router;
