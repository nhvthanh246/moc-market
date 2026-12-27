// Đọc và kiểm tra dữ liệu voucher gửi lên (dùng cho seller và admin).
// body: { code, discountValue, minOrderValue?, startAt, endAt, usageLimit }
const { badRequest } = require('../errors');
const { requireString, toInt, optionalInt } = require('../validate');

function readDate(body, field, label) {
  const value = body[field];
  const date = new Date(value);
  if (!value || Number.isNaN(date.getTime())) throw badRequest(`${label} không hợp lệ (dùng dạng ISO, vd 2026-12-31T23:59:59Z)`);
  // Cột TIMESTAMP lưu giờ UTC (xem src/db.js): gửi chuỗi ISO giờ UTC
  return date.toISOString();
}

// Trả về mảng giá trị theo đúng thứ tự cột trong VOUCHER_COLUMNS
function readVoucherBody(body) {
  return [
    requireString(body, 'code', 'mã voucher').toUpperCase(),
    toInt(body.discountValue, 'Giá trị giảm', { min: 1 }),
    optionalInt(body.minOrderValue, 'Giá trị đơn tối thiểu', { min: 0 }) ?? 0,
    readDate(body, 'startAt', 'Ngày bắt đầu'),
    readDate(body, 'endAt', 'Ngày kết thúc'),
    toInt(body.usageLimit, 'Số lượt sử dụng', { min: 1 }),
  ];
}

const VOUCHER_COLUMNS = 'code, discount_value, minimum_order_value, start_time, end_time, usage_limit';

module.exports = { readVoucherBody, VOUCHER_COLUMNS };
