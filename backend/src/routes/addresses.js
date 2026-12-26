// Sổ địa chỉ của khách hàng. Bảng addresses có khóa chính (account_id, address_name):
// id trong API chính là chuỗi địa chỉ (address_name), trên URL phải URL-encode.
//
// Quy tắc "đúng một địa chỉ mặc định" do trigger trg_address_single_default đảm bảo:
// - địa chỉ đầu tiên tự thành mặc định;
// - UPDATE ... SET is_default = TRUE cho đúng địa chỉ được chọn, trigger tự tắt địa chỉ mặc định cũ;
// - không được bỏ cờ mặc định, không được xóa địa chỉ mặc định khi còn địa chỉ khác.
const express = require('express');
const db = require('../db');
const { notFound } = require('../errors');
const { requireString } = require('../validate');
const { requireAuth } = require('../middleware/auth');

const router = express.Router();
router.use('/addresses', requireAuth);

function addressJson(r) {
  return { id: r.address_name, addressLine: r.address_name, isDefault: r.is_default };
}

const readAddressLine = (body) => requireString(body, 'addressLine', 'địa chỉ');

// GET /addresses — địa chỉ mặc định đứng đầu
router.get('/addresses', async (req, res) => {
  const rows = await db.query(
    'SELECT * FROM addresses WHERE account_id = $1 ORDER BY is_default DESC, address_name', [req.user.id]
  );
  res.json(rows.map(addressJson));
});

// POST /addresses  body: { addressLine, isDefault? } — địa chỉ đầu tiên tự động là mặc định
router.post('/addresses', async (req, res) => {
  const row = await db.queryOne(
    'INSERT INTO addresses (account_id, address_name, is_default) VALUES ($1, $2, $3) RETURNING *',
    [req.user.id, readAddressLine(req.body), req.body.isDefault === true]
  );
  res.status(201).json(addressJson(row));
});

// PUT /addresses/:id  body: { addressLine, isDefault? } — sửa địa chỉ = đổi address_name.
// isDefault = true: đặt làm mặc định. isDefault = false bị bỏ qua (không thể bỏ địa chỉ mặc định,
// hãy chọn địa chỉ khác làm mặc định).
router.put('/addresses/:id', async (req, res) => {
  const oldName = req.params.id;
  const newName = readAddressLine(req.body);
  const row = await db.withTransaction(async (client) => {
    const { rows: [updated] } = await client.query(
      `UPDATE addresses SET address_name = $3
        WHERE account_id = $1 AND address_name = $2 RETURNING *`,
      [req.user.id, oldName, newName]
    );
    if (!updated) throw notFound('Không tìm thấy địa chỉ');
    if (req.body.isDefault === true && !updated.is_default) {
      const { rows: [def] } = await client.query(
        `UPDATE addresses SET is_default = TRUE
          WHERE account_id = $1 AND address_name = $2 RETURNING *`,
        [req.user.id, newName]
      );
      return def;
    }
    return updated;
  });
  res.json(addressJson(row));
});

// POST /addresses/:id/default — đặt làm địa chỉ mặc định (trigger tự tắt địa chỉ mặc định cũ)
router.post('/addresses/:id/default', async (req, res) => {
  const row = await db.queryOne(
    'UPDATE addresses SET is_default = TRUE WHERE account_id = $1 AND address_name = $2 RETURNING *',
    [req.user.id, req.params.id]
  );
  if (!row) throw notFound('Không tìm thấy địa chỉ');
  res.json(addressJson(row));
});

// DELETE /addresses/:id — xóa địa chỉ mặc định khi còn địa chỉ khác: chuyển mặc định sang
// địa chỉ khác (đầu tiên theo thứ tự tên) rồi mới xóa, trong cùng một transaction.
router.delete('/addresses/:id', async (req, res) => {
  await db.withTransaction(async (client) => {
    const { rows: [address] } = await client.query(
      'SELECT * FROM addresses WHERE account_id = $1 AND address_name = $2 FOR UPDATE',
      [req.user.id, req.params.id]
    );
    if (!address) throw notFound('Không tìm thấy địa chỉ');
    if (address.is_default) {
      await client.query(
        `UPDATE addresses SET is_default = TRUE
          WHERE account_id = $1 AND address_name = (
            SELECT address_name FROM addresses
             WHERE account_id = $1 AND address_name <> $2
             ORDER BY address_name LIMIT 1)`,
        [req.user.id, req.params.id]
      );
    }
    await client.query('DELETE FROM addresses WHERE account_id = $1 AND address_name = $2',
      [req.user.id, req.params.id]);
  });
  res.status(204).end();
});

module.exports = router;
