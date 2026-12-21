// Giỏ hàng: mỗi tài khoản một giỏ, mỗi biến thể xuất hiện một lần.
const express = require('express');
const db = require('../db');
const { badRequest, notFound } = require('../errors');
const { toInt, idParam } = require('../validate');
const { requireAuth } = require('../middleware/auth');
const { variantLabel } = require('./product-json');

const router = express.Router();
router.use('/cart', requireAuth);

// Lấy id giỏ hàng, tạo mới nếu chưa có
async function getCartId(accountId) {
  const row = await db.queryOne(
    `INSERT INTO carts (account_id) VALUES ($1)
     ON CONFLICT (account_id) DO UPDATE SET account_id = EXCLUDED.account_id
     RETURNING cart_id`,
    [accountId]
  );
  return row.cart_id;
}

// GET /cart — các món trong giỏ, nhóm theo gian hàng (mỗi shop sẽ thành một đơn)
router.get('/cart', async (req, res) => {
  const rows = await db.query(
    `SELECT ci.variant_id, ci.quantity, pv.sku, pv.color, pv.size, pv.price, pv.stock_quantity,
            pv.is_active, p.product_id, p.name AS product_name, p.image_url, p.status AS product_status,
            s.shop_id, s.name AS shop_name, s.status AS shop_status,
            p.category_id, cat.name AS category_name
       FROM carts c
       JOIN cart_items ci USING (cart_id)
       JOIN product_variants pv USING (variant_id)
       JOIN products p USING (product_id)
       JOIN shops s ON s.shop_id = p.shop_id
       JOIN categories cat ON cat.category_id = p.category_id
      WHERE c.account_id = $1
      ORDER BY s.shop_id, ci.added_at`,
    [req.user.id]
  );

  const shops = [];
  for (const r of rows) {
    let group = shops.find((g) => g.shopId === r.shop_id);
    if (!group) {
      group = { shopId: r.shop_id, shopName: r.shop_name, items: [], subtotal: 0 };
      shops.push(group);
    }
    // available = còn bán được với số lượng trong giỏ
    const available = r.is_active && r.product_status === 'active' && r.shop_status === 'active'
      && r.quantity <= r.stock_quantity;
    group.items.push({
      variantId: r.variant_id, productId: r.product_id, productName: r.product_name,
      imageUrl: r.image_url, sku: r.sku, color: r.color, size: r.size, label: variantLabel(r), price: r.price,
      categoryId: r.category_id, categoryName: r.category_name,
      quantity: r.quantity, stockQuantity: r.stock_quantity, lineTotal: r.price * r.quantity, available,
    });
    group.subtotal += r.price * r.quantity;
  }
  res.json({ shops, total: shops.reduce((sum, g) => sum + g.subtotal, 0) });
});

// PUT /cart/items/:variantId  body: { quantity } — đặt số lượng (0 = xóa khỏi giỏ)
router.put('/cart/items/:variantId', async (req, res) => {
  const variantId = idParam(req, 'variantId');
  const quantity = toInt(req.body.quantity, 'Số lượng', { min: 0 });
  const cartId = await getCartId(req.user.id);

  if (quantity === 0) {
    await db.query('DELETE FROM cart_items WHERE cart_id = $1 AND variant_id = $2', [cartId, variantId]);
    return res.json({ variantId, quantity: 0 });
  }

  const variant = await db.queryOne(
    `SELECT pv.stock_quantity FROM product_variants pv
       JOIN products p USING (product_id) JOIN shops s ON s.shop_id = p.shop_id
      WHERE pv.variant_id = $1 AND pv.is_active AND p.status = 'active' AND s.status = 'active'`,
    [variantId]
  );
  if (!variant) throw notFound('Sản phẩm không tồn tại hoặc đã ngừng bán');
  if (quantity > variant.stock_quantity) {
    throw badRequest(`Chỉ còn ${variant.stock_quantity} sản phẩm trong kho`);
  }

  await db.query(
    `INSERT INTO cart_items (cart_id, variant_id, quantity) VALUES ($1, $2, $3)
     ON CONFLICT (cart_id, variant_id) DO UPDATE SET quantity = EXCLUDED.quantity`,
    [cartId, variantId, quantity]
  );
  res.json({ variantId, quantity });
});

// DELETE /cart/items/:variantId
router.delete('/cart/items/:variantId', async (req, res) => {
  const cartId = await getCartId(req.user.id);
  await db.query('DELETE FROM cart_items WHERE cart_id = $1 AND variant_id = $2', [cartId, idParam(req, 'variantId')]);
  res.status(204).end();
});

// DELETE /cart — xóa hết giỏ
router.delete('/cart', async (req, res) => {
  const cartId = await getCartId(req.user.id);
  await db.query('DELETE FROM cart_items WHERE cart_id = $1', [cartId]);
  res.status(204).end();
});

module.exports = router;
