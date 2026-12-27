// Sổ địa chỉ: id = chuỗi địa chỉ (address_name), đúng một địa chỉ mặc định (trigger trg_address_single_default).
const { test, before, after } = require('node:test');
const assert = require('node:assert/strict');
const { startTestApp, stopTestApp, login, variantBySku } = require('./helpers');

let ctx, api, lan, minhanh;
before(async () => {
  ctx = await startTestApp();
  api = ctx.api;
  lan = await login(api, 'lan@example.com');
  minhanh = await login(api, 'minhanh@example.com');
});
after(() => stopTestApp(ctx));

const path = (name) => `/addresses/${encodeURIComponent(name)}`;

test('seed: minhanh có 2 địa chỉ, mặc định là 227 Nguyễn Văn Cừ', async () => {
  const res = await api.get('/addresses').set(minhanh);
  assert.equal(res.status, 200);
  assert.deepEqual(res.body, [
    { id: '227 Nguyễn Văn Cừ, Quận 5, TP.HCM', addressLine: '227 Nguyễn Văn Cừ, Quận 5, TP.HCM', isDefault: true },
    { id: '12 Nguyễn Trãi, Phường Bến Thành, Quận 1, TP.HCM', addressLine: '12 Nguyễn Trãi, Phường Bến Thành, Quận 1, TP.HCM', isDefault: false },
  ]);
});

test('địa chỉ đầu tiên tự là mặc định; thêm địa chỉ mặc định mới thì tắt địa chỉ cũ', async () => {
  assert.deepEqual((await api.get('/addresses').set(lan)).body, []);

  const first = await api.post('/addresses').set(lan).send({ addressLine: '45 Lê Lợi, Hải Châu, Đà Nẵng' });
  assert.equal(first.status, 201);
  assert.equal(first.body.isDefault, true);
  assert.equal(first.body.id, '45 Lê Lợi, Hải Châu, Đà Nẵng');

  const second = await api.post('/addresses').set(lan).send({ addressLine: '12/3 Trần Phú, Hà Đông, Hà Nội' });
  assert.equal(second.body.isDefault, false);

  const third = await api.post('/addresses').set(lan).send({ addressLine: '9 Hùng Vương, Huế', isDefault: true });
  assert.equal(third.body.isDefault, true);
  const list = (await api.get('/addresses').set(lan)).body;
  assert.equal(list.filter((a) => a.isDefault).length, 1);
  assert.equal(list[0].id, '9 Hùng Vương, Huế');

  // Trùng địa chỉ → 409
  const dup = await api.post('/addresses').set(lan).send({ addressLine: '9 Hùng Vương, Huế' });
  assert.equal(dup.status, 409);
  assert.equal(dup.body.error.message, 'Địa chỉ này đã có trong sổ địa chỉ');
  assert.equal((await api.post('/addresses').set(lan).send({ addressLine: '  ' })).status, 400);
});

test('đặt mặc định, sửa địa chỉ (id có dấu "/" phải URL-encode)', async () => {
  const slash = '12/3 Trần Phú, Hà Đông, Hà Nội';
  const def = await api.post(`${path(slash)}/default`).set(lan);
  assert.equal(def.status, 200);
  assert.equal(def.body.isDefault, true);
  const list = (await api.get('/addresses').set(lan)).body;
  assert.deepEqual(list.filter((a) => a.isDefault).map((a) => a.id), [slash]);

  // Đổi tên địa chỉ mặc định: vẫn là mặc định; isDefault: false bị bỏ qua
  const renamed = await api.put(path(slash)).set(lan).send({ addressLine: '12/5 Trần Phú, Hà Đông, Hà Nội', isDefault: false });
  assert.equal(renamed.status, 200);
  assert.deepEqual(renamed.body, { id: '12/5 Trần Phú, Hà Đông, Hà Nội', addressLine: '12/5 Trần Phú, Hà Đông, Hà Nội', isDefault: true });

  // Sửa địa chỉ khác + đặt làm mặc định
  const other = await api.put(path('45 Lê Lợi, Hải Châu, Đà Nẵng')).set(lan)
    .send({ addressLine: '47 Lê Lợi, Hải Châu, Đà Nẵng', isDefault: true });
  assert.equal(other.body.isDefault, true);
  assert.equal((await api.get('/addresses').set(lan)).body.filter((a) => a.isDefault).length, 1);

  assert.equal((await api.put(path('không có')).set(lan).send({ addressLine: 'x' })).status, 404);
  assert.equal((await api.post(`${path('không có')}/default`).set(lan)).status, 404);
  // Không sửa được địa chỉ của người khác
  assert.equal((await api.put(path('9 Hùng Vương, Huế')).set(minhanh).send({ addressLine: 'hack' })).status, 404);
});

test('xóa địa chỉ mặc định: tự chuyển mặc định sang địa chỉ khác; xóa hết được', async () => {
  // Đang mặc định: 47 Lê Lợi; còn 12/5 Trần Phú và 9 Hùng Vương → mặc định mới = đầu tiên theo tên
  await api.delete(path('47 Lê Lợi, Hải Châu, Đà Nẵng')).set(lan).expect(204);
  const list = (await api.get('/addresses').set(lan)).body;
  assert.equal(list.length, 2);
  assert.deepEqual(list.filter((a) => a.isDefault).map((a) => a.id), ['12/5 Trần Phú, Hà Đông, Hà Nội']);

  await api.delete(path('9 Hùng Vương, Huế')).set(lan).expect(204);
  await api.delete(path('12/5 Trần Phú, Hà Đông, Hà Nội')).set(lan).expect(204);
  assert.deepEqual((await api.get('/addresses').set(lan)).body, []);
  assert.equal((await api.delete(path('9 Hùng Vương, Huế')).set(lan)).status, 404);
});

test('đặt hàng: addressId null = địa chỉ mặc định; chưa có địa chỉ → lỗi', async () => {
  const tote = await variantBySku(api, 'P02-TC');
  await api.put(`/cart/items/${tote.id}`).set(lan).send({ quantity: 1 }).expect(200);

  const noAddress = await api.post('/orders/checkout').set(lan).send({ addressId: null });
  assert.equal(noAddress.status, 400);
  assert.equal(noAddress.body.error.code, 'BUSINESS_RULE');

  await api.post('/addresses').set(lan).send({ addressLine: '1 Phố Huế, Hà Nội' }).expect(201);
  await api.post('/addresses').set(lan).send({ addressLine: '2 Phố Huế, Hà Nội' }).expect(201);
  // App bỏ trường null khi gửi: không có addressId = địa chỉ mặc định
  const res = await api.post('/orders/checkout').set(lan).send({});
  assert.equal(res.status, 201, JSON.stringify(res.body));
  assert.equal(res.body.orders[0].shippingAddress, '1 Phố Huế, Hà Nội');

  // Địa chỉ trên đơn là bản chụp: đổi / xóa địa chỉ không ảnh hưởng đơn cũ
  await api.post(`${path('2 Phố Huế, Hà Nội')}/default`).set(lan).expect(200);
  await api.delete(path('1 Phố Huế, Hà Nội')).set(lan).expect(204);
  const order = await api.get(`/orders/${res.body.orders[0].id}`).set(lan);
  assert.equal(order.body.shippingAddress, '1 Phố Huế, Hà Nội');
});
