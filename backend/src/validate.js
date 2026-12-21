// Các hàm kiểm tra dữ liệu đầu vào đơn giản.
const { badRequest } = require('./errors');

// Lấy chuỗi bắt buộc (đã bỏ khoảng trắng 2 đầu)
function requireString(body, field, label = field) {
  const value = body[field];
  if (typeof value !== 'string' || value.trim() === '') {
    throw badRequest(`Vui lòng nhập ${label}`);
  }
  return value.trim();
}

// Chuỗi không bắt buộc: trả về null nếu không có
function optionalString(body, field) {
  const value = body[field];
  if (value === undefined || value === null) return null;
  if (typeof value !== 'string') throw badRequest(`${field} phải là chuỗi`);
  return value.trim() === '' ? null : value.trim();
}

// Số nguyên (dùng cho id, giá, số lượng...)
function toInt(value, label, { min } = {}) {
  const n = Number(value);
  if (!Number.isInteger(n)) throw badRequest(`${label} phải là số nguyên`);
  if (min !== undefined && n < min) throw badRequest(`${label} phải lớn hơn hoặc bằng ${min}`);
  return n;
}

// Số nguyên không bắt buộc
function optionalInt(value, label, options) {
  if (value === undefined || value === null || value === '') return null;
  return toInt(value, label, options);
}

// Đọc id trên URL, vd /products/:id
function idParam(req, name = 'id') {
  return toInt(req.params[name], `Mã ${name}`, { min: 1 });
}

// Phân trang: ?page=1&size=20
function pagination(query) {
  const page = optionalInt(query.page, 'page', { min: 1 }) || 1;
  const size = Math.min(optionalInt(query.size, 'size', { min: 1 }) || 20, 100);
  return { page, size, offset: (page - 1) * size };
}

module.exports = { requireString, optionalString, toInt, optionalInt, idParam, pagination };
