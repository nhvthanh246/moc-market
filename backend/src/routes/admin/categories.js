// Quản lý danh mục nhiều cấp và tỉ lệ hoa hồng. (Xem cây danh mục: GET /categories)
const express = require('express');
const db = require('../../db');
const { badRequest, notFound } = require('../../errors');
const { requireString, optionalInt, idParam } = require('../../validate');

const router = express.Router();

// [parent_id, name, commission_rate]; commissionRate là số thập phân 0..1 (0.05 = 5%)
function readCategory(body) {
  const rate = body.commissionRate === undefined ? 0 : Number(body.commissionRate);
  if (Number.isNaN(rate) || rate < 0 || rate > 1) throw badRequest('Tỉ lệ hoa hồng phải từ 0 đến 1 (vd 0.05 = 5%)');
  return [optionalInt(body.parentId, 'Danh mục cha', { min: 1 }), requireString(body, 'name', 'tên danh mục'), rate];
}

function categoryJson(c) {
  return { id: c.category_id, parentId: c.parent_id, name: c.name, commissionRate: c.commission_rate };
}

// POST /admin/categories  body: { name, parentId?, commissionRate }
router.post('/admin/categories', async (req, res) => {
  const row = await db.queryOne(
    'INSERT INTO categories (parent_id, name, commission_rate) VALUES ($1, $2, $3) RETURNING *',
    readCategory(req.body)
  );
  res.status(201).json(categoryJson(row));
});

// PUT /admin/categories/:id — đổi tên, danh mục cha (trigger chặn vòng lặp), hoa hồng
router.put('/admin/categories/:id', async (req, res) => {
  const row = await db.queryOne(
    'UPDATE categories SET parent_id = $2, name = $3, commission_rate = $4 WHERE category_id = $1 RETURNING *',
    [idParam(req), ...readCategory(req.body)]
  );
  if (!row) throw notFound('Không tìm thấy danh mục');
  res.json(categoryJson(row));
});

// DELETE /admin/categories/:id — chỉ xóa được khi không còn danh mục con / sản phẩm
router.delete('/admin/categories/:id', async (req, res) => {
  const row = await db.queryOne('DELETE FROM categories WHERE category_id = $1 RETURNING category_id', [idParam(req)]);
  if (!row) throw notFound('Không tìm thấy danh mục');
  res.status(204).end();
});

module.exports = router;
