const { test, before, after } = require('node:test');
const assert = require('node:assert/strict');
const { startTestApp, stopTestApp, login } = require('./helpers');

let ctx, api, admin, lan;
before(async () => {
  ctx = await startTestApp();
  api = ctx.api;
  admin = await login(api, 'admin@example.com');
  lan = await login(api, 'lan@example.com');
});
after(() => stopTestApp(ctx));

test('báo cáo admin trả về số liệu từ các view', async () => {
  const res = await api.get('/admin/reports').set(admin);
  assert.equal(res.status, 200);
  // Seed có 2 đơn hoàn thành: tai nghe 690.000 (Âm thanh 3%) + túi tote 189.000 (Túi xách 5%)
  assert.equal(res.body.summary.completedOrders, 2);
  assert.equal(res.body.summary.grossRevenue, 690000 + 189000);
  assert.equal(res.body.summary.platformCommission, Math.round(690000 * 0.03) + Math.round(189000 * 0.05));
  assert.equal(res.body.revenueByShop.length, 2);
  assert.equal(res.body.topShops[0].shopName, 'Sound House');
  assert.ok(res.body.revenueByCategory.length >= 2);
  assert.equal(res.body.revenueByMonth.length, 1);
  assert.ok(res.body.cancelRate.length >= 2);
  assert.equal(res.body.topProducts.length, 2);

  assert.equal((await api.get('/admin/reports?from=2020-1').set(admin)).status, 400);
  assert.equal((await api.get('/admin/reports').set(lan)).status, 403);
});

test('đăng ký mở shop → chờ duyệt → admin duyệt → bán hàng', async () => {
  const shop = await api.post('/seller/shop').set(lan).send({ name: 'Lan Handmade', description: 'Đồ len' });
  assert.equal(shop.status, 201);
  assert.equal(shop.body.status, 'pending');

  const dup = await api.post('/seller/shop').set(lan).send({ name: 'Shop thứ hai' });
  assert.equal(dup.status, 409);
  assert.equal(dup.body.error.message, 'Mỗi tài khoản chỉ được mở một gian hàng');

  // Shop chờ duyệt: tạo được sản phẩm nhưng khách chưa thấy
  const product = await api.post('/seller/products').set(lan).send({
    categoryId: 1, name: 'Khăn len', description: 'Ấm áp',
    variants: [{ sku: 'KHAN-DO', color: 'Đỏ', price: 150000, stockQuantity: 3 },
               { sku: 'KHAN-XANH', color: 'Xanh', price: 150000, stockQuantity: 10 }],
  });
  assert.equal(product.status, 201, JSON.stringify(product.body));
  assert.equal(product.body.variants.length, 2);
  const productId = product.body.id;
  assert.equal((await api.get(`/products/${productId}`)).status, 404);
  assert.equal((await api.get(`/shops/${shop.body.id}`)).status, 404);

  const pendingShops = await api.get('/admin/shops?status=pending').set(admin);
  assert.ok(pendingShops.body.some((s) => s.id === shop.body.id));
  const approved = await api.post(`/admin/shops/${shop.body.id}/approve`).set(admin);
  assert.equal(approved.body.status, 'active');
  assert.equal((await api.post(`/admin/shops/${shop.body.id}/approve`).set(admin)).status, 400);

  assert.equal((await api.get(`/products/${productId}`)).status, 200);
  assert.equal((await api.get(`/shops/${shop.body.id}`)).status, 200);
  const list = await api.get(`/products?shopId=${shop.body.id}`);
  assert.equal(list.body.total, 1);

  // Lọc theo danh mục cha "Thời trang" có cả sản phẩm ở danh mục con
  const fashion = await api.get('/products?categoryId=1&size=50');
  assert.ok(fashion.body.items.some((p) => p.name === 'Túi tote Everyday'));

  // Biến thể trùng SKU → 409; xóa biến thể cuối cùng bị chặn
  const dupSku = await api.post(`/seller/products/${productId}/variants`).set(lan).send({ sku: 'KHAN-DO', color: 'Vàng', price: 1 });
  assert.equal(dupSku.status, 409);
  const [v1, v2] = product.body.variants;
  await api.delete(`/seller/variants/${v1.id}`).set(lan).expect(204);
  const last = await api.delete(`/seller/variants/${v2.id}`).set(lan);
  assert.equal(last.status, 400);
  assert.match(last.body.error.message, /ít nhất một biến thể/);

  // Ẩn sản phẩm → khách không thấy; seller vẫn thấy
  const hidden = await api.post(`/seller/products/${productId}/hide`).set(lan);
  assert.equal(hidden.body.status, 'hidden');
  assert.equal((await api.get(`/products/${productId}`)).status, 404);
  assert.equal((await api.get(`/seller/products/${productId}`).set(lan)).status, 200);

  // Seller khác không sửa được sản phẩm này
  const other = await login(api, 'sound@example.com');
  assert.equal((await api.put(`/seller/products/${productId}`).set(other).send({ categoryId: 1, name: 'Hack' })).status, 404);

  // Tạm ngưng shop → sản phẩm biến mất khỏi danh sách
  await api.post(`/seller/products/${productId}/show`).set(lan).expect(200);
  await api.post(`/admin/shops/${shop.body.id}/suspend`).set(admin).expect(200);
  assert.equal((await api.get(`/products?shopId=${shop.body.id}`)).body.total, 0);
});

test('seller tạo voucher cho shop mình', async () => {
  const seller = await login(api, 'minhanh@example.com');
  const body = {
    code: 'tet2027', discountType: 'fixed', discountValue: 15000, minOrderValue: 100000,
    startAt: '2026-01-01T00:00:00Z', endAt: '2027-12-31T00:00:00Z', usageLimit: 50,
  };
  const created = await api.post('/seller/vouchers').set(seller).send(body);
  assert.equal(created.status, 201);
  assert.equal(created.body.code, 'TET2027');
  assert.equal(created.body.shopId, 2);

  const badDates = await api.post('/seller/vouchers').set(seller).send({ ...body, code: 'X1', endAt: '2025-01-01T00:00:00Z' });
  assert.equal(badDates.status, 400);
  assert.equal(badDates.body.error.message, 'Ngày kết thúc phải sau ngày bắt đầu');

  const other = await login(api, 'sound@example.com');
  assert.equal((await api.put(`/seller/vouchers/${created.body.id}`).set(other).send(body)).status, 404);
  await api.delete(`/seller/vouchers/${created.body.id}`).set(seller).expect(204);
});

test('admin quản lý danh mục, voucher sàn, đơn vị vận chuyển', async () => {
  const cat = await api.post('/admin/categories').set(admin).send({ name: 'Áo khoác', parentId: 1, commissionRate: 0.07 });
  assert.equal(cat.status, 201);
  assert.equal(cat.body.commissionRate, 0.07);
  const dup = await api.post('/admin/categories').set(admin).send({ name: 'Áo khoác', parentId: 1 });
  assert.equal(dup.status, 409);
  // Vòng lặp: đặt "Thời trang" làm con của "Áo khoác"
  const cycle = await api.put('/admin/categories/1').set(admin).send({ name: 'Thời trang', parentId: cat.body.id, commissionRate: 0.05 });
  assert.equal(cycle.status, 400);
  assert.match(cycle.body.error.message, /vòng lặp/);
  const tree = await api.get('/categories');
  assert.ok(tree.body[0].children.some((c) => c.name === 'Áo khoác'));

  const voucher = await api.post('/admin/vouchers').set(admin).send({
    code: 'FREESHIP', discountType: 'fixed', discountValue: 30000,
    startAt: '2026-01-01T00:00:00Z', endAt: '2027-12-31T00:00:00Z', usageLimit: 1000,
  });
  assert.equal(voucher.status, 201);
  assert.equal(voucher.body.shopId, null);
  assert.ok((await api.get('/admin/vouchers').set(admin)).body.some((v) => v.code === 'FREESHIP'));

  const carrier = await api.post('/admin/carriers').set(admin).send({ name: 'J&T Express' });
  assert.equal(carrier.status, 201);
  await api.put(`/admin/carriers/${carrier.body.id}`).set(admin).send({ name: 'J&T Express', isActive: false }).expect(200);
  assert.ok(!(await api.get('/carriers')).body.some((c) => c.name === 'J&T Express'));
  // GHN đã có vận đơn trong seed → không xóa được
  assert.equal((await api.delete('/admin/carriers/1').set(admin)).status, 409);
});
