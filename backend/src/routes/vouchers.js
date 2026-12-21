// Voucher phía khách hàng: xem voucher đang có và kiểm tra trước khi đặt hàng.
const express = require('express');
const db = require('../db');
const { badRequest, notFound } = require('../errors');
const { requireString, toInt, optionalInt } = require('../validate');
const { requireAuth } = require('../middleware/auth');

const router = express.Router();

function voucherJson(v) {
  return {
    id: v.voucher_id,
    code: v.code,
    shopId: v.shop_id,               // null = voucher toàn sàn
    discountType: v.discount_type,   // 'fixed' (VND) hoặc 'percent' (%)
    discountValue: v.discount_value,
    maxDiscount: v.max_discount,
    minOrderValue: v.min_order_value,
    startAt: v.start_at,
    endAt: v.end_at,
    usageLimit: v.usage_limit,
    usedCount: v.used_count,
    refundUsageOnCancel: v.refund_usage_on_cancel,
    isActive: v.is_active,
  };
}

// Tính số tiền giảm — cùng công thức với hàm checkout trong schema.sql.
// Ném lỗi nếu voucher không dùng được.
function calculateDiscount(v, shopId, subtotal, shippingFee) {
  if (!v.is_active) throw badRequest(`Voucher ${v.code} đã ngừng áp dụng`);
  if (v.shop_id !== null && v.shop_id !== shopId) throw badRequest(`Voucher ${v.code} không áp dụng cho gian hàng này`);
  const now = new Date();
  if (now < v.start_at || now > v.end_at) throw badRequest(`Voucher ${v.code} ngoài thời gian hiệu lực`);
  if (v.used_count >= v.usage_limit) throw badRequest(`Voucher ${v.code} đã hết lượt sử dụng`);
  if (subtotal < v.min_order_value) {
    throw badRequest(`Đơn chưa đạt giá trị tối thiểu ${v.min_order_value} để dùng voucher ${v.code}`);
  }
  let discount = v.discount_type === 'fixed' ? v.discount_value : Math.floor((subtotal * v.discount_value) / 100);
  if (v.max_discount !== null) discount = Math.min(discount, v.max_discount);
  return Math.min(discount, subtotal + shippingFee);
}

// GET /vouchers?shopId= — voucher còn hiệu lực của shop đó và voucher toàn sàn
router.get('/vouchers', async (req, res) => {
  const shopId = optionalInt(req.query.shopId, 'shopId');
  const rows = await db.query(
    `SELECT * FROM vouchers
      WHERE is_active AND now() BETWEEN start_at AND end_at AND used_count < usage_limit
        AND (shop_id IS NULL OR shop_id = $1)
      ORDER BY shop_id NULLS FIRST, voucher_id`,
    [shopId]
  );
  res.json(rows.map(voucherJson));
});

// POST /vouchers/validate  body: { code, shopId, subtotal, shippingFee? }
router.post('/vouchers/validate', requireAuth, async (req, res) => {
  const code = requireString(req.body, 'code', 'mã voucher');
  const shopId = toInt(req.body.shopId, 'shopId', { min: 1 });
  const subtotal = toInt(req.body.subtotal, 'subtotal', { min: 0 });
  const shippingFee = optionalInt(req.body.shippingFee, 'shippingFee', { min: 0 }) ?? 30000;

  const voucher = await db.queryOne('SELECT * FROM vouchers WHERE upper(code) = upper($1)', [code]);
  if (!voucher) throw notFound(`Voucher ${code} không tồn tại`);
  const discount = calculateDiscount(voucher, shopId, subtotal, shippingFee);
  res.json({ valid: true, discount, voucher: voucherJson(voucher) });
});

module.exports = router;
module.exports.voucherJson = voucherJson;
