const { test, before, after } = require('node:test');
const assert = require('node:assert/strict');
const { startTestApp, stopTestApp, login, variantBySku } = require('./helpers');

let ctx, api, lan, addressId;
before(async () => {
  ctx = await startTestApp();
  api = ctx.api;
  lan = await login(api, 'lan@example.com');
  const addresses = await api.get('/addresses').set(lan);
  addressId = addresses.body.find((a) => a.isDefault).id;
});
after(() => stopTestApp(ctx));

const stockOf = async (sku) => (await variantBySku(api, sku)).stockQuantity;

test('kiểm tra voucher trước khi đặt', async () => {
  const ok = await api.post('/vouchers/validate').set(lan).send({ code: 'moc10', shopId: 2, subtotal: 378000 });
  assert.equal(ok.status, 200);
  assert.equal(ok.body.discount, 37800);

  const wrongShop = await api.post('/vouchers/validate').set(lan).send({ code: 'MOC10', shopId: 1, subtotal: 378000 });
  assert.equal(wrongShop.status, 400);
  assert.match(wrongShop.body.error.message, /không áp dụng/);

  const tooSmall = await api.post('/vouchers/validate').set(lan).send({ code: 'MOCMARKET20K', shopId: 1, subtotal: 100000 });
  assert.equal(tooSmall.status, 400);
  assert.match(tooSmall.body.error.message, /tối thiểu/);
});

test('đặt hàng: tách đơn theo shop, áp voucher, phí ship 30.000đ, tạo thanh toán pending', async () => {
  const headphones = await variantBySku(api, 'P01-TC'); // Sound House (shop 1)
  const tote = await variantBySku(api, 'P02-TC');       // Mộc Studio (shop 2)
  await api.put(`/cart/items/${headphones.id}`).set(lan).send({ quantity: 1 }).expect(200);
  await api.put(`/cart/items/${tote.id}`).set(lan).send({ quantity: 2 }).expect(200);

  const cart = await api.get('/cart').set(lan);
  assert.equal(cart.body.shops.length, 2);
  assert.equal(cart.body.total, 690000 + 2 * 189000);

  const res = await api.post('/orders/checkout').set(lan).send({
    addressId,
    voucherCodes: { 1: 'MOCMARKET20K', 2: 'MOC10' },
    paymentMethods: { 1: 'e_wallet' },
  });
  assert.equal(res.status, 201, JSON.stringify(res.body));
  assert.equal(res.body.orders.length, 2);

  const o1 = res.body.orders.find((o) => o.shopId === 1);
  assert.equal(o1.subtotal, 690000);
  assert.equal(o1.shippingFee, 30000);
  assert.equal(o1.discountAmount, 20000);
  assert.equal(o1.totalAmount, 700000);
  assert.equal(o1.status, 'pending');
  assert.equal(o1.voucherCode, 'MOCMARKET20K');
  assert.equal(o1.payments[0].method, 'e_wallet');
  assert.equal(o1.payments[0].status, 'pending');
  assert.equal(o1.payments[0].amount, 700000);

  const o2 = res.body.orders.find((o) => o.shopId === 2);
  assert.equal(o2.subtotal, 378000);
  assert.equal(o2.discountAmount, 37800);
  assert.equal(o2.totalAmount, 378000 + 30000 - 37800);
  assert.equal(o2.payments[0].method, 'cod');
  assert.equal(o2.items[0].variantLabel, 'Tiêu chuẩn');

  // trừ kho (seed đã bán 1 cái mỗi loại), giỏ trống
  assert.equal(await stockOf('P01-TC'), 18);
  assert.equal(await stockOf('P02-TC'), 17);
  assert.equal((await api.get('/cart').set(lan)).body.shops.length, 0);
});

test('thanh toán mô phỏng cho đơn ví điện tử', async () => {
  const [order] = (await api.get('/orders?status=pending').set(lan)).body.filter((o) => o.shopId === 1);
  const paid = await api.post(`/orders/${order.id}/pay`).set(lan);
  assert.equal(paid.status, 200);
  assert.equal(paid.body.payments[0].status, 'succeeded');
  assert.equal((await api.post(`/orders/${order.id}/pay`).set(lan)).status, 409);
});

test('chặn bán vượt tồn kho: không tạo đơn dở dang, kho giữ nguyên', async () => {
  const premium = await variantBySku(api, 'P01-CC'); // tồn kho 8
  const tooMany = await api.put(`/cart/items/${premium.id}`).set(lan).send({ quantity: 9 });
  assert.equal(tooMany.status, 400);
  assert.equal(tooMany.body.error.message, 'Chỉ còn 8 sản phẩm trong kho');

  await api.put(`/cart/items/${premium.id}`).set(lan).send({ quantity: 8 }).expect(200);

  // Người bán giảm tồn kho xuống 5 sau khi khách đã bỏ vào giỏ
  const seller = await login(api, 'sound@example.com');
  await api.put(`/seller/variants/${premium.id}`).set(seller)
    .send({ sku: 'P01-CC', size: 'Cao cấp', price: 790000, stockQuantity: 5 }).expect(200);

  const ordersBefore = (await api.get('/orders').set(lan)).body.length;
  const res = await api.post('/orders/checkout').set(lan).send({ addressId });
  assert.equal(res.status, 400);
  assert.equal(res.body.error.code, 'BUSINESS_RULE');
  assert.match(res.body.error.message, /chỉ còn 5/);

  assert.equal((await api.get('/orders').set(lan)).body.length, ordersBefore);
  assert.equal(await stockOf('P01-CC'), 5);
  assert.equal((await api.get('/cart').set(lan)).body.shops.length, 1, 'giỏ hàng vẫn còn');
  await api.delete('/cart').set(lan).expect(204);
});

test('giỏ trống hoặc địa chỉ của người khác → lỗi', async () => {
  const empty = await api.post('/orders/checkout').set(lan).send({ addressId });
  assert.equal(empty.status, 400);
  assert.equal(empty.body.error.message, 'Giỏ hàng trống');

  const minhanh = await login(api, 'minhanh@example.com');
  const tote = await variantBySku(api, 'P02-CC');
  await api.put(`/cart/items/${tote.id}`).set(minhanh).send({ quantity: 1 }).expect(200);
  const other = await api.post('/orders/checkout').set(minhanh).send({ addressId });
  assert.equal(other.status, 400);
  assert.match(other.body.error.message, /không thuộc tài khoản/);
});

test('hủy đơn: hoàn kho, hoàn lượt voucher, thanh toán pending → failed', async () => {
  const usedBefore = (await api.get('/vouchers?shopId=2')).body.find((v) => v.code === 'MOC10').usedCount;
  assert.equal(usedBefore, 1);

  const [order] = (await api.get('/orders?status=pending').set(lan)).body.filter((o) => o.shopId === 2);
  const res = await api.post(`/orders/${order.id}/cancel`).set(lan).send({ reason: 'Đổi ý' });
  assert.equal(res.status, 200);
  assert.equal(res.body.status, 'cancelled');
  assert.equal(res.body.cancelReason, 'Đổi ý');
  assert.equal(res.body.payments[0].status, 'failed');

  assert.equal(await stockOf('P02-TC'), 19);
  const usedAfter = (await api.get('/vouchers?shopId=2')).body.find((v) => v.code === 'MOC10').usedCount;
  assert.equal(usedAfter, 0);

  // Hủy lần nữa → trigger chặn
  const again = await api.post(`/orders/${order.id}/cancel`).set(lan);
  assert.equal(again.status, 400);

  // Người khác không xem/hủy được đơn này
  const minhanh = await login(api, 'minhanh@example.com');
  assert.equal((await api.get(`/orders/${order.id}`).set(minhanh)).status, 404);
});
