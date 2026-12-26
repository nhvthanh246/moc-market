// Thống kê cho người bán, tính bằng các function báo cáo của database (lọc theo shop):
// fn_revenue_by_time (theo ngày/tháng), fn_top_products (bán chạy), fn_cancel_rate (tỉ lệ hủy).
// Doanh thu = tiền hàng của đơn Completed (trước giảm giá, không gồm phí ship);
// hoa hồng sàn = total_commission (theo tỉ lệ hoa hồng chụp lúc đặt hàng).
const express = require('express');
const db = require('../../db');
const { requireSeller } = require('../../middleware/auth');
const { optionalInt } = require('../../validate');
const { orderStatusFromDb, money } = require('../../status');

const router = express.Router();

const ALL_TIME = ['1900-01-01', '9999-12-31'];
const LOW_STOCK_THRESHOLD = 5;

const isoDate = (d) => d.toISOString().slice(0, 10);

// GET /seller/stats?days=30
router.get('/seller/stats', requireSeller, async (req, res) => {
  const shopId = req.user.shopId;
  const days = Math.min(optionalInt(req.query.days, 'days', { min: 1 }) || 30, 365);
  const today = new Date();
  const from = new Date(today.getTime() - (days - 1) * 86400000);

  const byDay = await db.query(
    "SELECT * FROM fn_revenue_by_time($1::date, $2::date, 'day', $3::int)",
    [isoDate(from), isoDate(today), shopId]
  );
  const byMonth = await db.query(
    "SELECT * FROM fn_revenue_by_time($1::date, $2::date, 'month', $3::int)",
    [...ALL_TIME, shopId]
  );
  const bestSellers = await db.query(
    'SELECT * FROM fn_top_products(10, $1::date, $2::date, $3::int)', [...ALL_TIME, shopId]
  );
  const cancel = await db.queryOne(
    'SELECT * FROM fn_cancel_rate($1::date, $2::date, $3::int)', [...ALL_TIME, shopId]
  );
  const lowStock = await db.query(
    `SELECT p.product_id, p.product_name, v.variant_id, v.sku, v.stock_quantity
       FROM variants v JOIN products p ON p.product_id = v.product_id
      WHERE p.shop_id = $1 AND p.status <> 'discontinued' AND v.stock_quantity <= $2
      ORDER BY v.stock_quantity, v.sku`,
    [shopId, LOW_STOCK_THRESHOLD]
  );
  const counts = await db.query(
    'SELECT order_status, COUNT(*) AS count FROM orders WHERE shop_id = $1 GROUP BY order_status', [shopId]
  );

  const months = byMonth.map((r) => ({
    month: r.period.slice(0, 7),
    completedOrders: r.order_count,
    grossRevenue: money(r.total_revenue),
    platformCommission: money(r.total_commission),
    netRevenue: money(r.total_revenue) - money(r.total_commission),
  }));

  res.json({
    summary: {
      completedOrders: months.reduce((s, m) => s + m.completedOrders, 0),
      grossRevenue: months.reduce((s, m) => s + m.grossRevenue, 0),
      platformCommission: months.reduce((s, m) => s + m.platformCommission, 0),
      netRevenue: months.reduce((s, m) => s + m.netRevenue, 0),
      totalOrders: cancel.total_orders,
      cancelledOrders: cancel.canceled_orders,
      cancelRate: Number(cancel.cancel_rate_pct), // phần trăm, vd 12.5 = 12,5%
    },
    revenueByDay: byDay.map((r) => ({
      day: r.period, orders: r.order_count,
      revenue: money(r.total_revenue), commission: money(r.total_commission),
    })),
    revenueByMonth: months,
    bestSellers: bestSellers.map((r) => ({
      productId: r.product_id, name: r.product_name, unitsSold: r.total_sold, grossRevenue: money(r.total_revenue),
    })),
    lowStock: lowStock.map((r) => ({
      productId: r.product_id, productName: r.product_name, variantId: r.variant_id,
      sku: r.sku, stockQuantity: r.stock_quantity,
    })),
    orderCounts: Object.fromEntries(counts.map((r) => [orderStatusFromDb(r.order_status), r.count])),
  });
});

module.exports = router;
