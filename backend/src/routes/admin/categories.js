// Quản lý danh mục nhiều cấp và tỉ lệ hoa hồng. (Xem cây danh mục: GET /categories)
// Database chỉ chặn danh mục tự làm cha của chính nó (CHECK chk_categories_parent);
// chu trình nhiều cấp (A → B → A) do backend chặn khi sửa danh mục cha.
const express = require('express');
const db = require('../../db');
const { badRequest, notFound } = require('../../errors');
const { requireString, optionalInt, idParam } = require('../../validate');

const router = express.Router();

// commissionRate là số thập phân 0..1 (0.05 = 5%)
function readCategory(body) {
  const rate = body.commissionRate === undefined || body.commissionRate === null ? 0 : Number(body.commissionRate);
  if (Number.isNaN(rate) || rate < 0 || rate > 1) throw badRequest('Tỉ lệ hoa hồng phải từ 0 đến 1 (vd 0.05 = 5%)');
  return {
    parentId: optionalInt(body.parentId, 'Danh mục cha', { min: 1 }),
    name: requireString(body, 'name', 'tên danh mục'),
    rate,
  };
}

function categoryJson(c) {
  return {
    id: c.category_id, parentId: c.parent_category_id, name: c.category_name,
    commissionRate: Number(c.commission_rate),
  };
}

async function assertParentExists(parentId) {
  if (parentId === null) return;
  const parent = await db.queryOne('SELECT 1 FROM categories WHERE category_id = $1', [parentId]);
  if (!parent) throw badRequest('Danh mục cha không tồn tại');
}

// POST /admin/categories  body: { name, parentId?, commissionRate }
router.post('/admin/categories', async (req, res) => {
  const c = readCategory(req.body);
  await assertParentExists(c.parentId);
  const row = await db.queryOne(
    'INSERT INTO categories (parent_category_id, category_name, commission_rate) VALUES ($1, $2, $3) RETURNING *',
    [c.parentId, c.name, c.rate]
  );
  res.status(201).json(categoryJson(row));
});

// PUT /admin/categories/:id — đổi tên, danh mục cha, hoa hồng (đơn đã đặt giữ tỉ lệ đã chụp)
router.put('/admin/categories/:id', async (req, res) => {
  const id = idParam(req);
  const c = readCategory(req.body);
  await assertParentExists(c.parentId);
  if (c.parentId === id) throw badRequest('Danh mục không thể là cha của chính nó');

  const row = await db.withTransaction(async (client) => {
    // Khóa bảng categories (chỉ chặn ghi) để hai lần sửa đồng thời không cùng tạo chu trình
    await client.query('LOCK TABLE categories IN SHARE ROW EXCLUSIVE MODE');
    if (c.parentId !== null) {
      // Đi ngược từ danh mục cha mới lên gốc: gặp lại chính danh mục đang sửa = chu trình
      const { rows: [cycle] } = await client.query(
        `WITH RECURSIVE ancestors AS (
           SELECT category_id, parent_category_id FROM categories WHERE category_id = $1
           UNION
           SELECT c.category_id, c.parent_category_id
             FROM categories c JOIN ancestors a ON c.category_id = a.parent_category_id
         )
         SELECT 1 FROM ancestors WHERE category_id = $2`,
        [c.parentId, id]
      );
      if (cycle) throw badRequest('Không thể chọn danh mục con/cháu làm danh mục cha (tạo vòng lặp)');
    }
    const { rows: [updated] } = await client.query(
      `UPDATE categories SET parent_category_id = $2, category_name = $3, commission_rate = $4
        WHERE category_id = $1 RETURNING *`,
      [id, c.parentId, c.name, c.rate]
    );
    return updated;
  });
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
