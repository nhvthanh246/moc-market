// Đăng ký, đăng nhập, đổi mật khẩu, xem thông tin bản thân.
const express = require('express');
const bcrypt = require('bcryptjs');
const db = require('../db');
const { badRequest, unauthorized, forbidden } = require('../errors');
const { requireString, optionalString } = require('../validate');
const { signToken, loadUser, userJson, requireAuth } = require('../middleware/auth');

const router = express.Router();

function checkPassword(password) {
  if (password.length < 6) throw badRequest('Mật khẩu phải có ít nhất 6 ký tự');
}

// POST /auth/register — tài khoản mới luôn là customer.
// Trigger trg_account_create_cart tự tạo giỏ hàng cho tài khoản mới.
router.post('/auth/register', async (req, res) => {
  const username = requireString(req.body, 'username', 'tên đăng nhập');
  const email = requireString(req.body, 'email', 'email');
  const phone = requireString(req.body, 'phone', 'số điện thoại');
  const password = requireString(req.body, 'password', 'mật khẩu');
  // full_name bắt buộc trong database; không gửi thì dùng tên đăng nhập
  const fullName = optionalString(req.body, 'fullName') || username;
  checkPassword(password);

  const hash = await bcrypt.hash(password, 10);
  const row = await db.queryOne(
    `INSERT INTO accounts (username, full_name, password_hash, email, phone_number)
     VALUES ($1, $2, $3, $4, $5) RETURNING account_id`,
    [username, fullName, hash, email, phone]
  );
  const user = await loadUser(row.account_id);
  res.status(201).json({ token: signToken(row.account_id), user: userJson(user) });
});

// POST /auth/login — đăng nhập bằng email (hoặc tên đăng nhập) + mật khẩu
router.post('/auth/login', async (req, res) => {
  const login = requireString(req.body, 'email', 'email');
  const password = requireString(req.body, 'password', 'mật khẩu');

  const account = await db.queryOne(
    `SELECT account_id, password_hash, status FROM accounts
      WHERE lower(email) = lower($1) OR lower(username) = lower($1)`,
    [login]
  );
  if (!account || !(await bcrypt.compare(password, account.password_hash))) {
    throw unauthorized('Email hoặc mật khẩu không đúng');
  }
  if (account.status === 'locked') throw forbidden('Tài khoản đã bị khóa');

  const user = await loadUser(account.account_id);
  res.json({ token: signToken(account.account_id), user: userJson(user) });
});

// POST /auth/change-password
router.post('/auth/change-password', requireAuth, async (req, res) => {
  const oldPassword = requireString(req.body, 'oldPassword', 'mật khẩu cũ');
  const newPassword = requireString(req.body, 'newPassword', 'mật khẩu mới');
  checkPassword(newPassword);

  const account = await db.queryOne('SELECT password_hash FROM accounts WHERE account_id = $1', [req.user.id]);
  if (!(await bcrypt.compare(oldPassword, account.password_hash))) {
    throw badRequest('Mật khẩu cũ không đúng');
  }
  const hash = await bcrypt.hash(newPassword, 10);
  await db.query('UPDATE accounts SET password_hash = $1 WHERE account_id = $2', [hash, req.user.id]);
  res.json({ message: 'Đổi mật khẩu thành công' });
});

// GET /me
router.get('/me', requireAuth, (req, res) => {
  res.json(userJson(req.user.row));
});

// PUT /me — sửa họ tên, số điện thoại
router.put('/me', requireAuth, async (req, res) => {
  const fullName = optionalString(req.body, 'fullName');
  const phone = optionalString(req.body, 'phone');
  await db.query(
    `UPDATE accounts SET full_name = COALESCE($1, full_name), phone_number = COALESCE($2, phone_number)
      WHERE account_id = $3`,
    [fullName, phone, req.user.id]
  );
  res.json(userJson(await loadUser(req.user.id)));
});

module.exports = router;
