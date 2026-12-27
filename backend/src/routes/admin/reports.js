// Báo cáo toàn sàn — tính bằng các function báo cáo của database (docs/database/03_functions.sql):
// fn_revenue_by_shop, fn_revenue_by_category, fn_revenue_by_time, fn_top_products, fn_cancel_rate.
// Doanh thu = tiền hàng của đơn Completed (trước giảm giá, không gồm phí ship);
// hoa hồng sàn = total_commission (theo tỉ lệ hoa hồng chụp lúc đặt hàng).
// Lọc theo tháng: ?from=2026-01&to=2026-12 (hoặc theo ngày: ?from=2026-01-15&to=2026-02-15)
const express = require('express');
const db = require('../../db');
const { badRequest } = require('../../errors');
const { money } = require('../../status');

const router = express.Router();

// 'YYYY-MM' → ngày đầu tháng (from) / ngày cuối tháng (to); 'YYYY-MM-DD' giữ nguyên
function readDate(value, label, endOfMonth) {
  if (!value) return null;
  if (/^\d{4}-\d{2}-\d{2}$/.test(value)) return value;
  if (!/^\d{4}-\d{2}$/.test(value)) throw badRequest(`${label} phải có dạng YYYY-MM hoặc YYYY-MM-DD`);
  if (!endOfMonth) return value + '-01';
  const [y, m] = value.split('-').map(Number);
  const lastDay = new Date(Date.UTC(y, m, 0)).getUTCDate();
  return `${value}-${String(lastDay).padStart(2, '0')}`;
}

router.get('/admin/reports', async (req, res) => {
  const from = readDate(req.query.from, 'from', false) || '1900-01-01';
  const to = readDate(req.query.to, 'to', true) || '9999-12-31';
  const range = [from, to];

  const byShop = await db.query('SELECT * FROM fn_revenue_by_shop($1::date, $2::date)', range);
  const byCategory = await db.query('SELECT * FROM fn_revenue_by_category($1::date, $2::date)', range);
  const byMonth = await db.query("SELECT * FROM fn_revenue_by_time($1::date, $2::date, 'month', NULL)", range);
  const cancelRate = await db.query(
    `SELECT s.shop_id, s.shop_name, r.*
       FROM shops s CROSS JOIN LATERAL fn_cancel_rate($1::date, $2::date, s.shop_id) r
      ORDER BY r.cancel_rate_pct DESC, s.shop_id`,
    range
  );
  const overallCancel = await db.queryOne('SELECT * FROM fn_cancel_rate($1::date, $2::date, NULL)', range);
  const topProducts = await db.query('SELECT * FROM fn_top_products(10, $1::date, $2::date, NULL)', range);

  const revenue = (r) => ({
    completedOrders: r.order_count,
    grossRevenue: money(r.total_revenue),
    platformCommission: money(r.total_commission),
  });
  const sum = (rows, key) => rows.reduce((total, r) => total + Number(r[key] || 0), 0);
  const shops = byShop.map((r) => ({ shopId: r.shop_id, shopName: r.shop_name, ...revenue(r) }));

  res.json({
    summary: {
      completedOrders: sum(byShop, 'order_count'),
      grossRevenue: money(sum(byShop, 'total_revenue')),
      platformCommission: money(sum(byShop, 'total_commission')),
      totalOrders: overallCancel.total_orders,
      cancelledOrders: overallCancel.canceled_orders,
      cancelRate: Number(overallCancel.cancel_rate_pct), // phần trăm
    },
    // Mọi shop (kể cả chưa có doanh thu), doanh thu giảm dần
    revenueByShop: shops,
    // Mọi danh mục; doanh thu danh mục cha đã cộng dồn danh mục con
    revenueByCategory: byCategory.map((r) => ({
      categoryId: r.category_id, categoryName: r.category_name,
      grossRevenue: money(r.total_revenue), platformCommission: money(r.total_commission),
    })),
    revenueByMonth: byMonth.map((r) => ({ month: r.period.slice(0, 7), ...revenue(r) })),
    cancelRate: cancelRate.map((r) => ({
      shopId: r.shop_id, shopName: r.shop_name, totalOrders: r.total_orders,
      cancelledOrders: r.canceled_orders, cancelRate: Number(r.cancel_rate_pct), // phần trăm
    })),
    topShops: shops.filter((s) => s.completedOrders > 0).slice(0, 5),
    topProducts: topProducts.map((r) => ({
      productId: r.product_id, name: r.product_name, shopName: r.shop_name,
      unitsSold: r.total_sold, grossRevenue: money(r.total_revenue),
    })),
  });
});

module.exports = router;
