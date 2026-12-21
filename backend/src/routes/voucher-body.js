// Đọc và kiểm tra dữ liệu voucher gửi lên (dùng cho seller và admin).
const { badRequest } = require('../errors');
const { requireString, toInt, optionalInt } = require('../validate');

function readDate(body, field, label) {
  const value = body[field];
  const date = new Date(value);
  if (!value || Number.isNaN(date.getTime())) throw badRequest(`${label} không hợp lệ (dùng dạng ISO, vd 2026-12-31T23:59:59Z)`);
  return date;
}

// Trả về mảng giá trị theo đúng thứ tự cột:
// code, discount_type, discount_value, max_discount, min_order_value, start_at, end_at, usage_limit, refund_usage_on_cancel, is_active
function readVoucherBody(body) {
  const discountType = requireString(body, 'discountType', 'loại giảm giá');
  if (!['fixed', 'percent'].includes(discountType)) throw badRequest("discountType phải là 'fixed' hoặc 'percent'");
  return [
    requireString(body, 'code', 'mã voucher').toUpperCase(),
    discountType,
    toInt(body.discountValue, 'Giá trị giảm', { min: 1 }),
    optionalInt(body.maxDiscount, 'Mức giảm tối đa', { min: 1 }),
    optionalInt(body.minOrderValue, 'Giá trị đơn tối thiểu', { min: 0 }) ?? 0,
    readDate(body, 'startAt', 'Ngày bắt đầu'),
    readDate(body, 'endAt', 'Ngày kết thúc'),
    toInt(body.usageLimit, 'Số lượt sử dụng', { min: 1 }),
    body.refundUsageOnCancel !== false,
    body.isActive !== false, // không gửi = đang bật
  ];
}

const VOUCHER_COLUMNS = `code, discount_type, discount_value, max_discount, min_order_value,
  start_at, end_at, usage_limit, refund_usage_on_cancel, is_active`;

module.exports = { readVoucherBody, VOUCHER_COLUMNS };
