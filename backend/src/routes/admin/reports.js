// Báo cáo toàn sàn — đọc từ các VIEW trong schema.sql.
// Chỉ tính đơn đã hoàn thành (completed). Lọc theo tháng: ?from=2026-01&to=2026-12
const express = require('express');
const db = require('../../db');
const { badRequest } = require('../../errors');

const router = express.Router();

function readMonth(value, label) {
  if (!value) return null;
  if (!/^\d{4}-\d{2}$/.test(value)) throw badRequest(`${label} phải có dạng YYYY-MM`);
  return value + '-01';
}

router.get('/admin/reports', async (req, res) => {
  const from = readMonth(req.query.from, 'from') || '0001-01-01';
  const to = readMonth(req.query.to, 'to') || '9999-12-01';
  const range = [from, to];

  const byShop = await db.query(
    `SELECT s.shop_id, s.name, sum(r.completed_orders) AS completed_orders,
            sum(r.gross_revenue) AS gross_revenue, sum(r.platform_commission) AS platform_commission
       FROM shop_monthly_revenue r JOIN shops s USING (shop_id)
      WHERE r.month BETWEEN $1 AND $2
      GROUP BY s.shop_id, s.name ORDER BY gross_revenue DESC`,
    range
  );
  const byCategory = await db.query(
    `SELECT c.category_id, c.name, sum(r.units_sold) AS units_sold,
            sum(r.gross_revenue) AS gross_revenue, sum(r.platform_commission) AS platform_commission
       FROM category_monthly_revenue r JOIN categories c USING (category_id)
      WHERE r.month BETWEEN $1 AND $2
      GROUP BY c.category_id, c.name ORDER BY gross_revenue DESC`,
    range
  );
  const byMonth = await db.query(
    `SELECT to_char(month, 'YYYY-MM') AS month, sum(completed_orders) AS completed_orders,
            sum(gross_revenue) AS gross_revenue, sum(platform_commission) AS platform_commission
       FROM shop_monthly_revenue WHERE month BETWEEN $1 AND $2
      GROUP BY month ORDER BY month`,
    range
  );
  const cancelRate = await db.query(
    `SELECT s.shop_id, s.name, r.total_orders, r.cancelled_orders, r.cancel_rate
       FROM shop_cancellation_rate r JOIN shops s USING (shop_id) ORDER BY r.cancel_rate DESC, s.shop_id`
  );
  const topProducts = await db.query(
    `SELECT ps.product_id, ps.name, s.name AS shop_name, ps.units_sold, ps.gross_revenue
       FROM product_sales ps JOIN shops s USING (shop_id)
      ORDER BY ps.units_sold DESC, ps.gross_revenue DESC LIMIT 10`
  );

  const sum = (rows, key) => rows.reduce((total, r) => total + Number(r[key] || 0), 0);
  const money = (r) => ({
    completedOrders: r.completed_orders, grossRevenue: r.gross_revenue, platformCommission: r.platform_commission,
  });

  res.json({
    summary: {
      completedOrders: sum(byMonth, 'completed_orders'),
      grossRevenue: sum(byMonth, 'gross_revenue'),
      platformCommission: sum(byMonth, 'platform_commission'),
    },
    revenueByShop: byShop.map((r) => ({ shopId: r.shop_id, shopName: r.name, ...money(r) })),
    revenueByCategory: byCategory.map((r) => ({
      categoryId: r.category_id, categoryName: r.name, unitsSold: r.units_sold,
      grossRevenue: r.gross_revenue, platformCommission: r.platform_commission,
    })),
    revenueByMonth: byMonth.map((r) => ({ month: r.month, ...money(r) })),
    cancelRate: cancelRate.map((r) => ({
      shopId: r.shop_id, shopName: r.name, totalOrders: r.total_orders,
      cancelledOrders: r.cancelled_orders, cancelRate: r.cancel_rate,
    })),
    topShops: byShop.slice(0, 5).map((r) => ({ shopId: r.shop_id, shopName: r.name, ...money(r) })),
    topProducts: topProducts.map((r) => ({
      productId: r.product_id, name: r.name, shopName: r.shop_name,
      unitsSold: r.units_sold, grossRevenue: r.gross_revenue,
    })),
  });
});

module.exports = router;
