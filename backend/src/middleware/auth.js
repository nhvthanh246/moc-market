// Xác thực bằng JWT và phân quyền: customer, seller (có shop), admin.
const jwt = require('jsonwebtoken');
const config = require('../config');
const db = require('../db');
const { unauthorized, forbidden } = require('../errors');

function signToken(accountId) {
  return jwt.sign({ sub: String(accountId) }, config.jwtSecret, { expiresIn: config.jwtExpiresIn });
}

// Lấy thông tin tài khoản + gian hàng (nếu có) từ database
async function loadUser(accountId) {
  return db.queryOne(
    `SELECT a.account_id, a.username, a.email, a.phone_number, a.full_name, a.role, a.status, a.created_at,
            s.shop_id, s.shop_name, s.status AS shop_status
       FROM accounts a
       LEFT JOIN shops s ON s.owner_id = a.account_id
      WHERE a.account_id = $1`,
    [accountId]
  );
}

// Đổi dòng database sang JSON trả cho app
function userJson(row) {
  return {
    id: row.account_id,
    username: row.username,
    email: row.email,
    phone: row.phone_number,
    fullName: row.full_name,
    role: row.role,                 // 'customer' hoặc 'admin'
    isSeller: row.shop_id != null,  // seller = tài khoản có gian hàng
    status: row.status,
    shop: row.shop_id ? { id: row.shop_id, name: row.shop_name, status: row.shop_status } : null,
    createdAt: row.created_at,
  };
}

// Bắt buộc đăng nhập. Mỗi request đều đọc lại tài khoản từ DB,
// nên tài khoản bị khóa sẽ mất quyền ngay lập tức.
async function requireAuth(req, res, next) {
  const header = req.headers.authorization || '';
  const [type, token] = header.split(' ');
  if (type !== 'Bearer' || !token) throw unauthorized();

  let payload;
  try {
    payload = jwt.verify(token, config.jwtSecret);
  } catch {
    throw unauthorized('Phiên đăng nhập không hợp lệ hoặc đã hết hạn');
  }

  const row = await loadUser(Number(payload.sub));
  if (!row) throw unauthorized('Tài khoản không tồn tại');
  if (row.status === 'locked') throw forbidden('Tài khoản đã bị khóa');

  req.user = {
    id: row.account_id,
    role: row.role,
    shopId: row.shop_id,
    shopStatus: row.shop_status,
    row,
  };
  next();
}

function requireAdmin(req, res, next) {
  if (req.user.role !== 'admin') throw forbidden('Chỉ quản trị viên được thực hiện thao tác này');
  next();
}

// Seller: phải có gian hàng và gian hàng chưa bị đóng
function requireSeller(req, res, next) {
  if (!req.user.shopId) throw forbidden('Bạn chưa có gian hàng');
  if (req.user.shopStatus === 'closed') throw forbidden('Gian hàng của bạn đã bị đóng');
  next();
}

module.exports = { signToken, loadUser, userJson, requireAuth, requireAdmin, requireSeller };
