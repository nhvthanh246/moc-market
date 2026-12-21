// Bật/tắt voucher bằng cột is_active: tắt thì không dùng được, ngày hiệu lực giữ nguyên.
const { test, before, after } = require('node:test');
const assert = require('node:assert/strict');
const { startTestApp, stopTestApp, login } = require('./helpers');

let ctx, api, admin, minhanh;
before(async () => {
  ctx = await startTestApp();
  api = ctx.api;
  admin = await login(api, 'admin@example.com');
  minhanh = await login(api, 'minhanh@example.com');
});
after(() => stopTestApp(ctx));

test('admin tắt voucher toàn sàn: validate bị từ chối, bật lại dùng được, ngày không đổi', async () => {
  const list = await api.get('/admin/vouchers').set(admin);
  const voucher = list.body.find((v) => v.code === 'MOCMARKET20K');
  assert.ok(voucher, 'có voucher MOCMARKET20K trong seed');
  assert.equal(voucher.isActive, true);

  const off = await api.put(`/admin/vouchers/${voucher.id}`).set(admin).send({ ...voucher, isActive: false });
  assert.equal(off.status, 200);
  assert.equal(off.body.isActive, false);
  assert.equal(off.body.endAt, voucher.endAt);

  const shops = await api.get('/shops');
  const shopId = shops.body[0].id;
  const rejected = await api.post('/vouchers/validate').set(minhanh)
    .send({ code: 'MOCMARKET20K', shopId, subtotal: 500000 });
  assert.equal(rejected.status, 400);
  assert.match(rejected.body.error.message, /ngừng áp dụng/);

  const publicList = await api.get('/vouchers');
  assert.ok(!publicList.body.some((v) => v.code === 'MOCMARKET20K'));

  const on = await api.put(`/admin/vouchers/${voucher.id}`).set(admin).send({ ...voucher, isActive: true });
  assert.equal(on.body.isActive, true);
  const accepted = await api.post('/vouchers/validate').set(minhanh)
    .send({ code: 'MOCMARKET20K', shopId, subtotal: 500000 });
  assert.equal(accepted.status, 200);
});
