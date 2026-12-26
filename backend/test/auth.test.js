const { test, before, after } = require('node:test');
const assert = require('node:assert/strict');
const { startTestApp, stopTestApp, login } = require('./helpers');

let ctx, api;
before(async () => { ctx = await startTestApp(); api = ctx.api; });
after(() => stopTestApp(ctx));

test('đăng nhập đúng trả về token và thông tin người dùng', async () => {
  const res = await api.post('/auth/login').send({ email: 'minhanh@example.com', password: '123456' });
  assert.equal(res.status, 200);
  assert.ok(res.body.token);
  assert.equal(res.body.user.email, 'minhanh@example.com');
  assert.equal(res.body.user.isSeller, true);
  assert.equal(res.body.user.shop.name, 'Mộc Studio');
});

test('sai mật khẩu → 401 với lỗi tiếng Việt', async () => {
  const res = await api.post('/auth/login').send({ email: 'minhanh@example.com', password: 'sai' });
  assert.equal(res.status, 401);
  assert.equal(res.body.error.code, 'UNAUTHORIZED');
  assert.match(res.body.error.message, /mật khẩu/);
});

test('đăng ký tài khoản mới, trùng email → 409', async () => {
  const body = { username: 'tester', email: 'tester@example.com', phone: '0911111111', password: 'abcdef', fullName: 'Tester' };
  const res = await api.post('/auth/register').send(body);
  assert.equal(res.status, 201);
  assert.equal(res.body.user.role, 'customer');
  assert.equal(res.body.user.isSeller, false);

  const dup = await api.post('/auth/register').send({ ...body, username: 'tester2', phone: '0911111112' });
  assert.equal(dup.status, 409);
  assert.equal(dup.body.error.message, 'Email đã được sử dụng');

  const dupPhone = await api.post('/auth/register').send({ ...body, username: 'tester3', email: 't3@example.com' });
  assert.equal(dupPhone.status, 409);
  assert.equal(dupPhone.body.error.message, 'Số điện thoại đã được sử dụng');

  const shortPw = await api.post('/auth/register').send({ ...body, email: 'x@example.com', password: '123' });
  assert.equal(shortPw.status, 400);

  // full_name bắt buộc trong DB: không gửi fullName thì dùng tên đăng nhập
  const noName = await api.post('/auth/register').send({ username: 'khach', email: 'khach@example.com', phone: '0911111119', password: 'abcdef' });
  assert.equal(noName.status, 201);
  assert.equal(noName.body.user.fullName, 'khach');
  assert.equal(noName.body.user.phone, '0911111119');

  // Tài khoản mới có sẵn giỏ hàng (trigger trg_account_create_cart)
  const cart = await api.get('/cart').set({ Authorization: `Bearer ${noName.body.token}` });
  assert.equal(cart.status, 200);
  assert.deepEqual(cart.body.shops, []);
});

test('sửa họ tên, số điện thoại', async () => {
  const headers = await login(api, 'tester@example.com', 'abcdef');
  const res = await api.put('/me').set(headers).send({ fullName: 'Tester Mới', phone: '0911111199' });
  assert.equal(res.status, 200);
  assert.equal(res.body.fullName, 'Tester Mới');
  assert.equal(res.body.phone, '0911111199');
  // Đăng nhập bằng tên đăng nhập cũng được
  await login(api, 'tester', 'abcdef');
});

test('GET /me cần token', async () => {
  assert.equal((await api.get('/me')).status, 401);
  const bad = await api.get('/me').set('Authorization', 'Bearer abc');
  assert.equal(bad.status, 401);
  const ok = await api.get('/me').set(await login(api, 'lan@example.com'));
  assert.equal(ok.status, 200);
  assert.equal(ok.body.fullName, 'Trần Thị Lan');
});

test('phân quyền: customer không vào được admin; chưa có shop không vào được seller', async () => {
  const lan = await login(api, 'lan@example.com');
  assert.equal((await api.get('/admin/users').set(lan)).status, 403);
  const seller = await api.get('/seller/products').set(lan);
  assert.equal(seller.status, 403);
  assert.equal(seller.body.error.message, 'Bạn chưa có gian hàng');

  const owner = await login(api, 'minhanh@example.com');
  assert.equal((await api.get('/admin/users').set(owner)).status, 403);
  assert.equal((await api.get('/seller/products').set(owner)).status, 200);

  const admin = await login(api, 'admin@example.com');
  const users = await api.get('/admin/users').set(admin);
  assert.equal(users.status, 200);
  assert.ok(users.body.items.length >= 7);
});

test('đổi mật khẩu', async () => {
  const headers = await login(api, 'tester@example.com', 'abcdef');
  const wrong = await api.post('/auth/change-password').set(headers).send({ oldPassword: 'xxxxxx', newPassword: 'newpass' });
  assert.equal(wrong.status, 400);
  const ok = await api.post('/auth/change-password').set(headers).send({ oldPassword: 'abcdef', newPassword: 'newpass' });
  assert.equal(ok.status, 200);
  await login(api, 'tester@example.com', 'newpass');
});

test('admin khóa tài khoản → không đăng nhập được, token cũ bị từ chối; mở khóa → dùng lại được', async () => {
  const admin = await login(api, 'admin@example.com');
  const lan = await login(api, 'lan@example.com');
  const me = await api.get('/me').set(lan);

  const lock = await api.post(`/admin/users/${me.body.id}/lock`).set(admin);
  assert.equal(lock.status, 200);
  assert.equal(lock.body.status, 'locked');

  const res = await api.post('/auth/login').send({ email: 'lan@example.com', password: '123456' });
  assert.equal(res.status, 403);
  assert.equal(res.body.error.message, 'Tài khoản đã bị khóa');
  assert.equal((await api.get('/me').set(lan)).status, 403);

  // admin không tự khóa mình được
  const adminMe = await api.get('/me').set(admin);
  assert.equal((await api.post(`/admin/users/${adminMe.body.id}/lock`).set(admin)).status, 400);

  await api.post(`/admin/users/${me.body.id}/unlock`).set(admin).expect(200);
  await login(api, 'lan@example.com');
});
