// Quản lý tài khoản: xem danh sách, khóa, mở khóa.
const express = require('express');
const db = require('../../db');
const { badRequest, notFound } = require('../../errors');
const { idParam, pagination } = require('../../validate');
const { loadUser, userJson } = require('../../middleware/auth');

const router = express.Router();

// GET /admin/users?q=&status=&role=&page=&size=
router.get('/admin/users', async (req, res) => {
  const { page, size, offset } = pagination(req.query);
  const where = ['true'];
  const params = [];
  const add = (v) => { params.push(v); return `$${params.length}`; };
  if (req.query.q) {
    const p = add('%' + req.query.q + '%');
    where.push(`(a.username ILIKE ${p} OR a.email ILIKE ${p} OR a.full_name ILIKE ${p} OR a.phone_number ILIKE ${p})`);
  }
  if (req.query.status) where.push(`a.status = ${add(req.query.status)}`);
  if (req.query.role) where.push(`a.role = ${add(req.query.role)}`);

  const rows = await db.query(
    `SELECT a.account_id, a.username, a.email, a.phone_number, a.full_name, a.role, a.status, a.created_at,
            s.shop_id, s.shop_name, s.status AS shop_status
       FROM accounts a LEFT JOIN shops s ON s.owner_id = a.account_id
      WHERE ${where.join(' AND ')}
      ORDER BY a.account_id LIMIT ${add(size)} OFFSET ${add(offset)}`,
    params
  );
  res.json({ items: rows.map(userJson), page, size });
});

async function setStatus(req, res, status) {
  const id = idParam(req);
  if (id === req.user.id) throw badRequest('Không thể tự khóa/mở khóa tài khoản của chính mình');
  const account = await db.queryOne('SELECT role FROM accounts WHERE account_id = $1', [id]);
  if (!account) throw notFound('Không tìm thấy tài khoản');
  // Giống bản mock trong app: không khóa tài khoản quản trị khác
  if (status === 'locked' && account.role === 'admin') throw badRequest('Không thể khóa tài khoản quản trị');
  await db.query('UPDATE accounts SET status = $2 WHERE account_id = $1', [id, status]);
  res.json(userJson(await loadUser(id)));
}

// POST /admin/users/:id/lock — tài khoản bị khóa không đăng nhập và không gọi API được nữa
router.post('/admin/users/:id/lock', (req, res) => setStatus(req, res, 'locked'));
// POST /admin/users/:id/unlock
router.post('/admin/users/:id/unlock', (req, res) => setStatus(req, res, 'active'));

module.exports = router;
