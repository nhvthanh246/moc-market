// Đơn vị vận chuyển (GHN, GHTK, Viettel Post...) — bảng shipments.
const express = require('express');
const db = require('../../db');
const { notFound } = require('../../errors');
const { requireString, idParam } = require('../../validate');

const router = express.Router();

const carrierJson = (c) => ({ id: c.shipment_id, name: c.shipment_name });
const readName = (body) => requireString(body, 'name', 'tên đơn vị vận chuyển');

// GET /admin/carriers
router.get('/admin/carriers', async (req, res) => {
  const rows = await db.query('SELECT * FROM shipments ORDER BY shipment_id');
  res.json(rows.map(carrierJson));
});

// POST /admin/carriers  body: { name }
router.post('/admin/carriers', async (req, res) => {
  const row = await db.queryOne('INSERT INTO shipments (shipment_name) VALUES ($1) RETURNING *', [readName(req.body)]);
  res.status(201).json(carrierJson(row));
});

// PUT /admin/carriers/:id  body: { name }
router.put('/admin/carriers/:id', async (req, res) => {
  const row = await db.queryOne('UPDATE shipments SET shipment_name = $2 WHERE shipment_id = $1 RETURNING *',
    [idParam(req), readName(req.body)]);
  if (!row) throw notFound('Không tìm thấy đơn vị vận chuyển');
  res.json(carrierJson(row));
});

// DELETE /admin/carriers/:id — đã có đơn hàng dùng đơn vị này thì không xóa được (409)
router.delete('/admin/carriers/:id', async (req, res) => {
  const row = await db.queryOne('DELETE FROM shipments WHERE shipment_id = $1 RETURNING shipment_id', [idParam(req)]);
  if (!row) throw notFound('Không tìm thấy đơn vị vận chuyển');
  res.status(204).end();
});

module.exports = router;
