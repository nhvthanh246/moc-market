// Voucher phía khách hàng: xem voucher đang có và kiểm tra trước khi đặt hàng.
// Voucher chỉ giảm một số tiền cố định (discount_value); shop_id NULL = voucher toàn sàn.
const express = require('express');
const db = require('../db');
const { badRequest, notFound } = require('../errors');
const { requireString, toInt, optionalInt } = require('../validate');
const { requireAuth } = require('../middleware/auth');
const { money } = require('../status');

const router = express.Router();

function voucherJson(v) {
  return {
    id: v.voucher_id,
    code: v.code,
    shopId: v.shop_id,               // null = voucher toàn sàn
    discountValue: money(v.discount_value),
    minOrderValue: money(v.minimum_order_value),
    startAt: v.start_time,
    endAt: v.end_time,
    usageLimit: v.usage_limit,
    usedCount: v.used_count,
  };
}

// Kiểm tra giống trigger trg_order_apply_voucher; tiền giảm = min(discount_value, tiền hàng).
// Ném lỗi nếu voucher không dùng được.
function calculateDiscount(v, shopId, subtotal) {
  const now = new Date();
  if (now < v.start_time || now > v.end_time) throw badRequest(`Voucher ${v.code} không trong thời gian hiệu lực`);
  if (v.shop_id !== null && v.shop_id !== shopId) throw badRequest(`Voucher ${v.code} không áp dụng cho shop này`);
  if (v.used_count >= v.usage_limit) throw badRequest(`Voucher ${v.code} đã hết lượt sử dụng`);
  if (subtotal < money(v.minimum_order_value)) {
    throw badRequest(`Đơn chưa đạt giá trị tối thiểu ${money(v.minimum_order_value)} để dùng voucher ${v.code}`);
  }
  return Math.min(money(v.discount_value), subtotal);
}

// GET /vouchers?shopId= — voucher còn hiệu lực, còn lượt của shop đó và voucher toàn sàn
router.get('/vouchers', async (req, res) => {
  const shopId = optionalInt(req.query.shopId, 'shopId');
  const rows = await db.query(
    `SELECT * FROM vouchers
      WHERE LOCALTIMESTAMP BETWEEN start_time AND end_time AND used_count < usage_limit
        AND (shop_id IS NULL OR shop_id = $1)
      ORDER BY shop_id NULLS FIRST, voucher_id`,
    [shopId]
  );
  res.json(rows.map(voucherJson));
});

// POST /vouchers/validate  body: { code, shopId, subtotal } — subtotal = tiền hàng của shop đó
router.post('/vouchers/validate', requireAuth, async (req, res) => {
  const code = requireString(req.body, 'code', 'mã voucher').toUpperCase();
  const shopId = toInt(req.body.shopId, 'shopId', { min: 1 });
  const subtotal = toInt(req.body.subtotal, 'subtotal', { min: 0 });

  const voucher = await db.queryOne('SELECT * FROM vouchers WHERE code = $1', [code]);
  if (!voucher) throw notFound(`Voucher ${code} không tồn tại`);
  const discount = calculateDiscount(voucher, shopId, subtotal);
  res.json({ valid: true, discount, voucher: voucherJson(voucher) });
});

module.exports = router;
module.exports.voucherJson = voucherJson;
