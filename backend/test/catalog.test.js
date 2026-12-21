// Các API danh mục dùng cho app Android: danh sách shop công khai, sản phẩm kèm biến thể,
// email chủ shop, mở lại gian hàng.
const { test, before, after } = require('node:test');
const assert = require('node:assert/strict');
const { startTestApp, stopTestApp, login } = require('./helpers');

let ctx, api, admin, minhanh, sound;
before(async () => {
  ctx = await startTestApp();
  api = ctx.api;
  admin = await login(api, 'admin@example.com');
  minhanh = await login(api, 'minhanh@example.com');
  sound = await login(api, 'sound@example.com');
});
after(() => stopTestApp(ctx));

test('GET /shops trả các shop đang hoạt động, không lộ email chủ shop', async () => {
  const res = await api.get('/shops');
  assert.equal(res.status, 200);
  assert.equal(res.body.length, 5);
  assert.ok(res.body.every((s) => s.status === 'active'));
  assert.ok(res.body.some((s) => s.name === 'Mộc Studio'));
  assert.ok(res.body.every((s) => s.ownerEmail === undefined && s.owner === undefined));
});

test('GET /products kèm biến thể đang bán (giá, tồn kho dạng số)', async () => {
  const res = await api.get('/products?size=100');
  assert.equal(res.status, 200);
  assert.equal(res.body.items.length, 8);
  for (const p of res.body.items) {
    assert.equal(p.variants.length, 2);
    assert.equal(typeof p.variants[0].price, 'number');
    assert.equal(typeof p.variants[0].stockQuantity, 'number');
  }
});

test('GET /seller/products kèm mọi biến thể; /seller/shop có ownerEmail', async () => {
  const shop = await api.get('/seller/shop').set(minhanh);
  assert.equal(shop.status, 200);
  assert.equal(shop.body.ownerEmail, 'minhanh@example.com');

  const list = await api.get('/seller/products').set(minhanh);
  assert.equal(list.status, 200);
  const product = list.body[0];
  assert.ok(product.variants.length >= 1);

  // Tắt một biến thể: khách không thấy nữa, người bán vẫn thấy
  const variant = product.variants[0];
  const off = await api.put(`/seller/variants/${variant.id}`).set(minhanh).send({
    sku: variant.sku, color: variant.color, size: variant.size, price: variant.price,
    stockQuantity: variant.stockQuantity, isActive: false,
  });
  assert.equal(off.status, 200);
  const sellerAgain = await api.get('/seller/products').set(minhanh);
  assert.ok(sellerAgain.body.find((p) => p.id === product.id).variants.some((v) => v.id === variant.id && !v.isActive));
  const publicList = await api.get('/products?size=100');
  assert.ok(!publicList.body.items.find((p) => p.id === product.id).variants.some((v) => v.id === variant.id));
});

test('admin: /admin/shops có ownerEmail; mở lại shop đã đóng', async () => {
  const shops = await api.get('/admin/shops').set(admin);
  const soundHouse = shops.body.find((s) => s.name === 'Sound House');
  assert.equal(soundHouse.ownerEmail, 'sound@example.com');

  assert.equal((await api.post(`/admin/shops/${soundHouse.id}/reopen`).set(admin)).status, 400); // đang active
  assert.equal((await api.post(`/admin/shops/${soundHouse.id}/close`).set(admin)).body.status, 'closed');
  assert.ok(!(await api.get('/shops')).body.some((s) => s.id === soundHouse.id));
  assert.equal((await api.get('/seller/products').set(sound)).status, 403);

  const reopened = await api.post(`/admin/shops/${soundHouse.id}/reopen`).set(admin);
  assert.equal(reopened.status, 200);
  assert.equal(reopened.body.status, 'active');
  assert.ok((await api.get('/shops')).body.some((s) => s.id === soundHouse.id));
  // Shop đã hoạt động lại thì không "mở lại" lần nữa
  assert.equal((await api.post(`/admin/shops/${soundHouse.id}/reopen`).set(admin)).status, 400);
});
