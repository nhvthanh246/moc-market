// Các API phục vụ app Android tải dữ liệu: /admin/orders, /reviews, customerEmail trong đơn,
// không khóa được tài khoản admin.
const { test, before, after } = require('node:test');
const assert = require('node:assert/strict');
const { startTestApp, stopTestApp, login } = require('./helpers');

let ctx, api, admin, lan, minhanh;
before(async () => {
  ctx = await startTestApp();
  api = ctx.api;
  admin = await login(api, 'admin@example.com');
  lan = await login(api, 'lan@example.com');
  minhanh = await login(api, 'minhanh@example.com');
});
after(() => stopTestApp(ctx));

test('đơn hàng có customerEmail', async () => {
  const res = await api.get('/orders').set(minhanh);
  assert.equal(res.status, 200);
  assert.ok(res.body.length > 0);
  for (const order of res.body) assert.equal(order.customerEmail, 'minhanh@example.com');
});

test('GET /admin/orders: admin thấy mọi đơn, lọc theo trạng thái/shop; người khác bị 403', async () => {
  const all = await api.get('/admin/orders?size=100').set(admin);
  assert.equal(all.status, 200);
  assert.ok(all.body.length >= 2);
  assert.ok(all.body.every((o) => typeof o.id === 'number' && o.customerEmail));

  const completed = await api.get('/admin/orders?status=completed').set(admin);
  assert.ok(completed.body.length >= 2);
  assert.ok(completed.body.every((o) => o.status === 'completed'));
  assert.ok(completed.body.every((o) => o.shipment && o.shipment.carrierName === 'GHN' && o.shipment.trackingCode));
  assert.ok(completed.body.every((o) => o.payments.every((p) => p.method === 'cod' && p.status === 'succeeded')));
  assert.equal((await api.get('/admin/orders?status=failed').set(admin)).body.length, 0);
  assert.equal((await api.get('/admin/orders?status=done').set(admin)).status, 400);

  const shop1 = await api.get('/admin/orders?shopId=1').set(admin);
  assert.ok(shop1.body.every((o) => o.shopId === 1));

  assert.equal((await api.get('/admin/orders?shopId=abc').set(admin)).status, 400);
  assert.equal((await api.get('/admin/orders').set(lan)).status, 403);
  assert.equal((await api.get('/admin/orders')).status, 401);
});

test('GET /reviews trả orderId/variantId/productId, lọc theo productIds', async () => {
  // Seed: minhanh có đơn hoàn thành; viết một bình luận để chắc chắn có dữ liệu
  const order = (await api.get('/orders?status=completed').set(minhanh)).body[0];
  const item = order.items[0];
  await api.post(`/orders/${order.id}/items/${item.variantId}/reviews`).set(minhanh)
    .send({ comment: 'Rất tốt' }).expect(201);

  const res = await api.get(`/reviews?productIds=${item.productId},999`);
  assert.equal(res.status, 200);
  const mine = res.body.find((r) => r.comment === 'Rất tốt');
  assert.ok(mine);
  assert.equal(mine.orderId, order.id);
  assert.equal(mine.variantId, item.variantId);
  assert.equal(mine.productId, item.productId);
  assert.equal(mine.customerName, 'Nguyễn Minh Anh');
  assert.ok(res.body.every((r) => r.productId === item.productId));

  assert.equal(mine.rating, 5);
  assert.equal(mine.variantLabel, 'Tiêu chuẩn');
  assert.equal(typeof mine.id, 'number');

  const latest = await api.get('/reviews');
  assert.ok(latest.body.some((r) => r.id === mine.id));
  assert.equal(latest.body.length, 3); // 2 bình luận của seed + 1 vừa viết
  assert.equal((await api.get('/reviews?productIds=x')).status, 400);
});

test('không khóa được tài khoản admin khác', async () => {
  const other = await api.post('/auth/register').send({
    username: 'admin2', email: 'admin2@example.com', phone: '0909000002', password: '123456', fullName: 'Admin 2',
  });
  assert.equal(other.status, 201, JSON.stringify(other.body));
  const id = other.body.user.id;
  // Tài khoản mới là customer: khóa được, mở khóa được
  assert.equal((await api.post(`/admin/users/${id}/lock`).set(admin)).body.status, 'locked');
  assert.equal((await api.post(`/admin/users/${id}/unlock`).set(admin)).body.status, 'active');

  // Nâng lên admin (API không có chức năng này nên sửa thẳng database)
  await require('../src/db').query("UPDATE accounts SET role = 'admin' WHERE account_id = $1", [id]);
  const res = await api.post(`/admin/users/${id}/lock`).set(admin);
  assert.equal(res.status, 400);
  assert.equal(res.body.error.message, 'Không thể khóa tài khoản quản trị');
  assert.equal((await api.post('/admin/users/999999/lock').set(admin)).status, 404);
});
