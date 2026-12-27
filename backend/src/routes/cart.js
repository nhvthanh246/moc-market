// Giỏ hàng: mỗi tài khoản đúng một giỏ (carts 1-1 với accounts, trigger tạo sẵn khi đăng ký),
// mỗi biến thể xuất hiện một lần. Thêm/tăng số lượng dùng hàm fn_add_to_cart của database.
const express = require('express');
const db = require('../db');
const { toInt, idParam } = require('../validate');
const { requireAuth } = require('../middleware/auth');
const { money } = require('../status');

const router = express.Router();
router.use('/cart', requireAuth);

// GET /cart — các món trong giỏ, nhóm theo gian hàng (mỗi shop sẽ thành một đơn)
router.get('/cart', async (req, res) => {
  const rows = await db.query(
    `SELECT ci.variant_id, ci.quantity, v.sku, v.type, v.color, v.size, v.unit_price, v.stock_quantity,
            v.image_url, p.product_id, p.product_name, p.status AS product_status,
            s.shop_id, s.shop_name, s.status AS shop_status,
            p.category_id, cat.category_name
       FROM carts c
       JOIN cart_items ci ON ci.cart_id = c.cart_id
       JOIN variants v ON v.variant_id = ci.variant_id
       JOIN products p ON p.product_id = v.product_id
       JOIN shops s ON s.shop_id = p.shop_id
       JOIN categories cat ON cat.category_id = p.category_id
      WHERE c.customer_id = $1
      ORDER BY s.shop_id, ci.variant_id`,
    [req.user.id]
  );

  const shops = [];
  for (const r of rows) {
    let group = shops.find((g) => g.shopId === r.shop_id);
    if (!group) {
      group = { shopId: r.shop_id, shopName: r.shop_name, items: [], subtotal: 0 };
      shops.push(group);
    }
    const price = money(r.unit_price);
    // available = còn bán được với số lượng trong giỏ
    const available = r.product_status === 'active' && r.shop_status === 'active'
      && r.quantity <= r.stock_quantity;
    group.items.push({
      variantId: r.variant_id, productId: r.product_id, productName: r.product_name,
      imageUrl: r.image_url, sku: r.sku, color: r.color, size: r.size, label: r.type, price,
      categoryId: r.category_id, categoryName: r.category_name,
      quantity: r.quantity, stockQuantity: r.stock_quantity, lineTotal: price * r.quantity, available,
    });
    group.subtotal += price * r.quantity;
  }
  res.json({ shops, total: shops.reduce((sum, g) => sum + g.subtotal, 0) });
});

// PUT /cart/items/:variantId  body: { quantity } — đặt số lượng tuyệt đối (0 = xóa khỏi giỏ).
// Tăng: gọi fn_add_to_cart(phần chênh lệch) — hàm kiểm tra tài khoản, sản phẩm đang bán, tồn kho.
// Giảm: UPDATE trực tiếp.
router.put('/cart/items/:variantId', async (req, res) => {
  const variantId = idParam(req, 'variantId');
  const quantity = toInt(req.body.quantity, 'Số lượng', { min: 0 });

  await db.withTransaction(async (client) => {
    // Khóa giỏ hàng (giống fn_add_to_cart) để hai lần bấm liên tiếp không đọc sai số lượng hiện tại
    const { rows: [cart] } = await client.query(
      'SELECT cart_id FROM carts WHERE customer_id = $1 FOR UPDATE', [req.user.id]
    );
    const { rows: [item] } = await client.query(
      'SELECT quantity FROM cart_items WHERE cart_id = $1 AND variant_id = $2', [cart.cart_id, variantId]
    );
    const current = item ? item.quantity : 0;

    if (quantity === 0) {
      await client.query('DELETE FROM cart_items WHERE cart_id = $1 AND variant_id = $2', [cart.cart_id, variantId]);
    } else if (quantity > current) {
      await client.query('SELECT fn_add_to_cart($1::int, $2::int, $3::int)', [req.user.id, variantId, quantity - current]);
    } else if (quantity < current) {
      await client.query('UPDATE cart_items SET quantity = $3 WHERE cart_id = $1 AND variant_id = $2',
        [cart.cart_id, variantId, quantity]);
    }
  });
  res.json({ variantId, quantity });
});

// DELETE /cart/items/:variantId
router.delete('/cart/items/:variantId', async (req, res) => {
  await db.query(
    `DELETE FROM cart_items
      WHERE cart_id = (SELECT cart_id FROM carts WHERE customer_id = $1) AND variant_id = $2`,
    [req.user.id, idParam(req, 'variantId')]
  );
  res.status(204).end();
});

// DELETE /cart — xóa hết các món trong giỏ (giỏ vẫn còn)
router.delete('/cart', async (req, res) => {
  await db.query(
    'DELETE FROM cart_items WHERE cart_id = (SELECT cart_id FROM carts WHERE customer_id = $1)', [req.user.id]
  );
  res.status(204).end();
});

module.exports = router;
