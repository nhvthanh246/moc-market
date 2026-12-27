// Báo cáo admin (có hoa hồng), mở shop → duyệt → bán hàng, voucher người bán / toàn sàn,
// danh mục (chặn chu trình nhiều cấp), đơn vị vận chuyển.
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

test('báo cáo admin tính từ các function báo cáo, có hoa hồng sàn', async () => {
  const res = await api.get('/admin/reports').set(admin);
  assert.equal(res.status, 200);
  // Seed có 2 đơn hoàn thành: tai nghe 690.000 (Âm thanh 3%) + túi tote 189.000 (Túi xách 5%)
  const commission = 690000 * 0.03 + 189000 * 0.05;
  assert.equal(res.body.summary.completedOrders, 2);
  assert.equal(res.body.summary.grossRevenue, 690000 + 189000);
  assert.equal(res.body.summary.platformCommission, commission);
  assert.equal(res.body.summary.totalOrders, 2);
  assert.equal(res.body.summary.cancelRate, 0);

  assert.equal(res.body.revenueByShop.length, 5); // mọi shop, kể cả chưa có doanh thu
  assert.deepEqual(res.body.revenueByShop[0],
    { shopId: 1, shopName: 'Sound House', completedOrders: 1, grossRevenue: 690000, platformCommission: 20700 });
  assert.deepEqual(res.body.topShops.map((s) => s.shopName), ['Sound House', 'Mộc Studio']);

  // Doanh thu danh mục cha cộng dồn danh mục con
  const byCat = Object.fromEntries(res.body.revenueByCategory.map((c) => [c.categoryName, c]));
  assert.equal(byCat['Điện tử'].grossRevenue, 690000);
  assert.equal(byCat['Âm thanh'].grossRevenue, 690000);
  assert.equal(byCat['Thời trang'].grossRevenue, 189000);
  assert.equal(byCat['Thời trang'].platformCommission, 9450);
  assert.equal(byCat['Nhà cửa'].grossRevenue, 0);

  assert.equal(res.body.revenueByMonth.length, 1);
  assert.equal(res.body.revenueByMonth[0].platformCommission, commission);
  assert.equal(res.body.cancelRate.length, 5);
  assert.deepEqual(res.body.topProducts.map((p) => [p.name, p.unitsSold, p.grossRevenue]),
    [['Tai nghe không dây Studio', 1, 690000], ['Túi tote Everyday', 1, 189000]]);

  // Lọc theo khoảng tháng không có đơn
  const old = await api.get('/admin/reports?from=2020-01&to=2020-12').set(admin);
  assert.equal(old.body.summary.completedOrders, 0);
  assert.equal(old.body.topProducts.length, 0);

  assert.equal((await api.get('/admin/reports?from=2020-1').set(admin)).status, 400);
  const reversed = await api.get('/admin/reports?from=2026-12&to=2026-01').set(admin);
  assert.equal(reversed.status, 400);
  assert.equal(reversed.body.error.code, 'BUSINESS_RULE');
  assert.equal((await api.get('/admin/reports').set(lan)).status, 403);
});

test('đăng ký mở shop → chờ duyệt → admin duyệt → bán hàng', async () => {
  const shop = await api.post('/seller/shop').set(lan).send({ name: 'Lan Handmade' });
  assert.equal(shop.status, 201);
  assert.equal(shop.body.status, 'pending');
  assert.equal(shop.body.name, 'Lan Handmade');

  const dup = await api.post('/seller/shop').set(lan).send({ name: 'Shop thứ hai' });
  assert.equal(dup.status, 409);
  assert.equal(dup.body.error.message, 'Mỗi tài khoản chỉ được mở một gian hàng');

  // Shop chờ duyệt: tạo được sản phẩm nhưng khách chưa thấy
  const product = await api.post('/seller/products').set(lan).send({
    categoryId: 1, name: 'Khăn len', description: 'Ấm áp',
    variants: [{ sku: 'KHAN-DO', label: 'Đỏ', color: 'Đỏ', price: 150000, stockQuantity: 3 },
               { sku: 'KHAN-XANH', label: 'Xanh', color: 'Xanh', price: 150000, stockQuantity: 10 }],
  });
  assert.equal(product.status, 201, JSON.stringify(product.body));
  assert.equal(product.body.variants.length, 2);
  const productId = product.body.id;
  assert.equal((await api.get(`/products/${productId}`)).status, 404);
  assert.equal((await api.get(`/shops/${shop.body.id}`)).status, 404);

  const pendingShops = await api.get('/admin/shops?status=pending').set(admin);
  assert.ok(pendingShops.body.some((s) => s.id === shop.body.id && s.ownerEmail === 'lan@example.com'));
  const approved = await api.post(`/admin/shops/${shop.body.id}/approve`).set(admin);
  assert.equal(approved.body.status, 'active');
  assert.equal(approved.body.name, 'Lan Handmade');
  assert.equal((await api.post(`/admin/shops/${shop.body.id}/approve`).set(admin)).status, 400);

  assert.equal((await api.get(`/products/${productId}`)).status, 200);
  assert.equal((await api.get(`/shops/${shop.body.id}`)).status, 200);
  const list = await api.get(`/products?shopId=${shop.body.id}`);
  assert.equal(list.body.total, 1);

  // Lọc theo danh mục cha "Thời trang" có cả sản phẩm ở danh mục con
  const fashion = await api.get('/products?categoryId=1&size=50');
  assert.ok(fashion.body.items.some((p) => p.name === 'Túi tote Everyday'));
  assert.ok(fashion.body.items.some((p) => p.name === 'Khăn len'));

  // Ẩn sản phẩm → khách không thấy; seller vẫn thấy
  const hidden = await api.post(`/seller/products/${productId}/hide`).set(lan);
  assert.equal(hidden.body.status, 'hidden');
  assert.equal((await api.get(`/products/${productId}`)).status, 404);
  assert.equal((await api.get(`/seller/products/${productId}`).set(lan)).status, 200);

  // Tạm ngưng shop → sản phẩm biến mất khỏi danh sách
  await api.post(`/seller/products/${productId}/show`).set(lan).expect(200);
  await api.post(`/admin/shops/${shop.body.id}/suspend`).set(admin).expect(200);
  assert.equal((await api.get(`/products?shopId=${shop.body.id}`)).body.total, 0);
});

test('seller tạo voucher giảm cố định cho shop mình', async () => {
  const seller = await login(api, 'minhanh@example.com');
  const body = {
    code: 'tet2027', discountValue: 15000, minOrderValue: 100000,
    startAt: '2026-01-01T00:00:00Z', endAt: '2027-12-31T00:00:00Z', usageLimit: 50,
  };
  const created = await api.post('/seller/vouchers').set(seller).send(body);
  assert.equal(created.status, 201, JSON.stringify(created.body));
  assert.deepEqual(created.body, {
    id: created.body.id, code: 'TET2027', shopId: 2, discountValue: 15000, minOrderValue: 100000,
    startAt: '2026-01-01T00:00:00.000Z', endAt: '2027-12-31T00:00:00.000Z', usageLimit: 50, usedCount: 0,
  });
  assert.ok((await api.get('/seller/vouchers').set(seller)).body.some((v) => v.code === 'TET2027'));

  const badDates = await api.post('/seller/vouchers').set(seller).send({ ...body, code: 'X1', endAt: '2025-01-01T00:00:00Z' });
  assert.equal(badDates.status, 400);
  assert.equal(badDates.body.error.message, 'Ngày kết thúc phải sau ngày bắt đầu');
  const dup = await api.post('/seller/vouchers').set(seller).send(body);
  assert.equal(dup.status, 409);
  assert.equal(dup.body.error.message, 'Mã voucher đã tồn tại');
  assert.equal((await api.post('/seller/vouchers').set(seller).send({ ...body, code: 'X2', discountValue: 0 })).status, 400);

  const edited = await api.put(`/seller/vouchers/${created.body.id}`).set(seller).send({ ...body, discountValue: 25000 });
  assert.equal(edited.body.discountValue, 25000);

  const other = await login(api, 'sound@example.com');
  assert.equal((await api.put(`/seller/vouchers/${created.body.id}`).set(other).send(body)).status, 404);
  await api.delete(`/seller/vouchers/${created.body.id}`).set(seller).expect(204);
});

test('admin quản lý danh mục (chặn chu trình nhiều cấp), voucher sàn, đơn vị vận chuyển', async () => {
  const cat = await api.post('/admin/categories').set(admin).send({ name: 'Áo khoác', parentId: 1, commissionRate: 0.07 });
  assert.equal(cat.status, 201);
  assert.deepEqual(cat.body, { id: cat.body.id, parentId: 1, name: 'Áo khoác', commissionRate: 0.07 });
  const grandchild = await api.post('/admin/categories').set(admin).send({ name: 'Áo phao', parentId: cat.body.id, commissionRate: 0.07 });
  assert.equal(grandchild.status, 201);

  // Chu trình 2 cấp: "Thời trang" làm con của "Áo khoác"; 3 cấp: con của "Áo phao"
  for (const parentId of [cat.body.id, grandchild.body.id]) {
    const cycle = await api.put('/admin/categories/1').set(admin).send({ name: 'Thời trang', parentId, commissionRate: 0.05 });
    assert.equal(cycle.status, 400);
    assert.match(cycle.body.error.message, /vòng lặp/);
  }
  const self = await api.put('/admin/categories/1').set(admin).send({ name: 'Thời trang', parentId: 1, commissionRate: 0.05 });
  assert.equal(self.status, 400);
  assert.equal((await api.post('/admin/categories').set(admin).send({ name: 'X', parentId: 999 })).status, 400);
  assert.equal((await api.post('/admin/categories').set(admin).send({ name: 'X', commissionRate: 2 })).status, 400);

  // Chuyển "Áo phao" lên làm con trực tiếp của "Thời trang": hợp lệ
  const moved = await api.put(`/admin/categories/${grandchild.body.id}`).set(admin).send({ name: 'Áo phao', parentId: 1, commissionRate: 0.08 });
  assert.equal(moved.status, 200);
  assert.equal(moved.body.commissionRate, 0.08);
  const tree = await api.get('/categories');
  assert.ok(tree.body[0].children.some((c) => c.name === 'Áo khoác'));
  assert.ok(tree.body[0].children.some((c) => c.name === 'Áo phao'));

  // Danh mục còn sản phẩm / danh mục con → không xóa được
  assert.equal((await api.delete('/admin/categories/1').set(admin)).status, 409);
  await api.delete(`/admin/categories/${grandchild.body.id}`).set(admin).expect(204);

  const voucher = await api.post('/admin/vouchers').set(admin).send({
    code: 'FREESHIP', discountValue: 30000,
    startAt: '2026-01-01T00:00:00Z', endAt: '2027-12-31T00:00:00Z', usageLimit: 1000,
  });
  assert.equal(voucher.status, 201);
  assert.equal(voucher.body.shopId, null);
  assert.equal(voucher.body.minOrderValue, 0);
  assert.ok((await api.get('/admin/vouchers').set(admin)).body.some((v) => v.code === 'FREESHIP'));
  // Chưa dùng trong đơn nào → xóa được
  await api.delete(`/admin/vouchers/${voucher.body.id}`).set(admin).expect(204);

  const carrier = await api.post('/admin/carriers').set(admin).send({ name: 'J&T Express' });
  assert.equal(carrier.status, 201);
  assert.deepEqual(carrier.body, { id: carrier.body.id, name: 'J&T Express' });
  const renamed = await api.put(`/admin/carriers/${carrier.body.id}`).set(admin).send({ name: 'J&T' });
  assert.equal(renamed.body.name, 'J&T');
  assert.equal((await api.post('/admin/carriers').set(admin).send({ name: 'GHN' })).status, 409);
  assert.ok((await api.get('/carriers')).body.some((c) => c.name === 'J&T'));
  await api.delete(`/admin/carriers/${carrier.body.id}`).set(admin).expect(204);
  // GHN đã được dùng trong đơn của seed → không xóa được
  assert.equal((await api.delete('/admin/carriers/1').set(admin)).status, 409);
});
