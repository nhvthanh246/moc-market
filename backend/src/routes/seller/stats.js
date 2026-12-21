// Thống kê cho người bán: doanh thu theo ngày/tháng, bán chạy, sắp hết hàng.
// Doanh thu chỉ tính đơn đã hoàn thành (completed).
const express = require('express');
const db = require('../../db');
const { requireSeller } = require('../../middleware/auth');
const { optionalInt } = require('../../validate');

const router = express.Router();

// GET /seller/stats?days=30
router.get('/seller/stats', requireSeller, async (req, res) => {
  const shopId = req.user.shopId;
  const days = Math.min(optionalInt(req.query.days, 'days', { min: 1 }) || 30, 365);

  const byDay = await db.query(
    `SELECT to_char(date_trunc('day', o.completed_at), 'YYYY-MM-DD') AS day,
            count(*) AS orders, sum(o.subtotal) AS revenue
       FROM orders o
      WHERE o.shop_id = $1 AND o.status = 'completed'
        AND o.completed_at >= now() - make_interval(days => $2)
      GROUP BY 1 ORDER BY 1`,
    [shopId, days]
  );
  const byMonth = await db.query(
    `SELECT to_char(month, 'YYYY-MM') AS month, completed_orders, gross_revenue, platform_commission
       FROM shop_monthly_revenue WHERE shop_id = $1 ORDER BY month`,
    [shopId]
  );
  const bestSellers = await db.query(
    `SELECT product_id, name, units_sold, gross_revenue FROM product_sales
      WHERE shop_id = $1 ORDER BY units_sold DESC, gross_revenue DESC LIMIT 10`,
    [shopId]
  );
  const lowStock = await db.query(
    `SELECT product_id, product_name, variant_id, sku, stock_quantity FROM low_stock_variants
      WHERE shop_id = $1 ORDER BY stock_quantity, sku`,
    [shopId]
  );
  const counts = await db.query(
    'SELECT status, count(*) AS count FROM orders WHERE shop_id = $1 GROUP BY status', [shopId]
  );

  res.json({
    revenueByDay: byDay.map((r) => ({ day: r.day, orders: r.orders, revenue: r.revenue })),
    revenueByMonth: byMonth.map((r) => ({
      month: r.month, completedOrders: r.completed_orders,
      grossRevenue: r.gross_revenue, platformCommission: r.platform_commission,
      netRevenue: r.gross_revenue - r.platform_commission,
    })),
    bestSellers: bestSellers.map((r) => ({
      productId: r.product_id, name: r.name, unitsSold: r.units_sold, grossRevenue: r.gross_revenue,
    })),
    lowStock: lowStock.map((r) => ({
      productId: r.product_id, productName: r.product_name, variantId: r.variant_id,
      sku: r.sku, stockQuantity: r.stock_quantity,
    })),
    orderCounts: Object.fromEntries(counts.map((r) => [r.status, r.count])),
  });
});

module.exports = router;
