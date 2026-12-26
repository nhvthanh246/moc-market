// Giỏ hàng (fn_add_to_cart), voucher giảm cố định, đặt hàng tách theo shop (fn_place_order),
// chặn bán vượt kho, hủy đơn hoàn kho + hoàn lượt voucher.
const { test, before, after } = require('node:test');
const assert = require('node:assert/strict');
const { startTestApp, stopTestApp, login, variantBySku, sql } = require('./helpers');

let ctx, api, lan, admin;
const LAN_ADDRESS = '45 Lê Lợi, Quận Hải Châu, Đà Nẵng';
before(async () => {
  ctx = await startTestApp();
  api = ctx.api;
  lan = await login(api, 'lan@example.com');
  admin = await login(api, 'admin@example.com');
  await api.post('/addresses').set(lan).send({ addressLine: LAN_ADDRESS }).expect(201);
});
after(() => stopTestApp(ctx));

const stockOf = async (sku) => (await variantBySku(api, sku)).stockQuantity;
const usedCount = async (code) => (await api.get('/vouchers')).body.concat((await api.get('/vouchers?shopId=2')).body)
  .find((v) => v.code === code).usedCount;

test('voucher: chỉ giảm số tiền cố định, kiểm tra trước khi đặt', async () => {
  const list = await api.get('/vouchers?shopId=2');
  const moc10 = list.body.find((v) => v.code === 'MOC10');
  assert.deepEqual(Object.keys(moc10).sort(),
    ['code', 'discountValue', 'endAt', 'id', 'minOrderValue', 'shopId', 'startAt', 'usageLimit', 'usedCount']);
  assert.equal(moc10.discountValue, 10000);
  assert.equal(moc10.minOrderValue, 150000);
  // Không truyền shopId: chỉ voucher toàn sàn
  assert.deepEqual((await api.get('/vouchers')).body.map((v) => v.code), ['MOCMARKET20K']);

  const ok = await api.post('/vouchers/validate').set(lan).send({ code: 'moc10', shopId: 2, subtotal: 378000 });
  assert.equal(ok.status, 200);
  assert.equal(ok.body.discount, 10000);

  const wrongShop = await api.post('/vouchers/validate').set(lan).send({ code: 'MOC10', shopId: 1, subtotal: 378000 });
  assert.equal(wrongShop.status, 400);
  assert.match(wrongShop.body.error.message, /không áp dụng/);

  const tooSmall = await api.post('/vouchers/validate').set(lan).send({ code: 'MOCMARKET20K', shopId: 1, subtotal: 100000 });
  assert.equal(tooSmall.status, 400);
  assert.match(tooSmall.body.error.message, /tối thiểu/);

  assert.equal((await api.post('/vouchers/validate').set(lan).send({ code: 'KHONGCO', shopId: 1, subtotal: 1 })).status, 404);
});

test('giỏ hàng: số lượng tuyệt đối, tăng qua fn_add_to_cart, giảm, xóa', async () => {
  const lamp = await variantBySku(api, 'P04-TC');
  await api.put(`/cart/items/${lamp.id}`).set(lan).send({ quantity: 2 }).expect(200);
  await api.put(`/cart/items/${lamp.id}`).set(lan).send({ quantity: 5 }).expect(200);
  let cart = await api.get('/cart').set(lan);
  const item = cart.body.shops[0].items[0];
  assert.equal(item.quantity, 5);
  assert.equal(item.label, 'Tiêu chuẩn');
  assert.equal(item.sku, 'P04-TC');
  assert.equal(item.imageUrl, '/images/product_desk_lamp.jpg');
  assert.equal(item.lineTotal, 5 * 329000);
  assert.equal(item.available, true);

  await api.put(`/cart/items/${lamp.id}`).set(lan).send({ quantity: 1 }).expect(200);
  cart = await api.get('/cart').set(lan);
  assert.equal(cart.body.shops[0].items[0].quantity, 1);

  await api.put(`/cart/items/${lamp.id}`).set(lan).send({ quantity: 0 }).expect(200);
  assert.equal((await api.get('/cart').set(lan)).body.shops.length, 0);

  // Biến thể không tồn tại → lỗi từ fn_add_to_cart
  const missing = await api.put('/cart/items/9999').set(lan).send({ quantity: 1 });
  assert.equal(missing.status, 400);
  assert.equal(missing.body.error.code, 'BUSINESS_RULE');
});

test('đặt hàng: tách đơn theo shop, voucher cố định, phí ship 30.000đ, thanh toán pending', async () => {
  const headphones = await variantBySku(api, 'P01-TC'); // Sound House (shop 1)
  const tote = await variantBySku(api, 'P02-TC');       // Mộc Studio (shop 2)
  await api.put(`/cart/items/${headphones.id}`).set(lan).send({ quantity: 1 }).expect(200);
  await api.put(`/cart/items/${tote.id}`).set(lan).send({ quantity: 2 }).expect(200);

  const cart = await api.get('/cart').set(lan);
  assert.equal(cart.body.shops.length, 2);
  assert.equal(cart.body.total, 690000 + 2 * 189000);

  const res = await api.post('/orders/checkout').set(lan).send({
    addressId: LAN_ADDRESS,
    voucherCodes: { 1: 'MOCMARKET20K', 2: 'moc10' },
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
  assert.equal(o1.shippingAddress, LAN_ADDRESS);
  assert.equal(o1.shipment, null);
  assert.deepEqual(o1.payments.map((p) => [p.method, p.status, p.amount]), [['e_wallet', 'pending', 700000]]);
  assert.equal(o1.items[0].commissionRate, 0.03);
  for (const removed of ['recipientName', 'recipientPhone', 'cancelReason', 'updatedAt', 'cancelledAt', 'completedAt']) {
    assert.ok(!(removed in o1), removed);
  }

  const o2 = res.body.orders.find((o) => o.shopId === 2);
  assert.equal(o2.subtotal, 378000);
  assert.equal(o2.discountAmount, 10000);
  assert.equal(o2.totalAmount, 378000 + 30000 - 10000);
  assert.equal(o2.voucherCode, 'MOC10');
  assert.equal(o2.payments[0].method, 'cod');
  assert.deepEqual(o2.items[0], {
    variantId: tote.id, productId: tote.productId, productName: 'Túi tote Everyday', variantLabel: 'Tiêu chuẩn',
    imageUrl: '/images/product_tote_bag.jpg', unitPrice: 189000, quantity: 2, lineTotal: 378000,
    commissionRate: 0.05, rating: null,
  });

  // Trừ kho (seed đã bán 1 cái mỗi loại), giỏ trống, voucher tăng lượt dùng
  assert.equal(await stockOf('P01-TC'), 18);
  assert.equal(await stockOf('P02-TC'), 17);
  assert.equal((await api.get('/cart').set(lan)).body.shops.length, 0);
  assert.equal(await usedCount('MOC10'), 1);
  assert.equal(await usedCount('MOCMARKET20K'), 1);

  // Voucher đã dùng trong đơn thì không xóa được
  const seller = await login(api, 'minhanh@example.com');
  const moc10 = (await api.get('/seller/vouchers').set(seller)).body.find((v) => v.code === 'MOC10');
  const del = await api.delete(`/seller/vouchers/${moc10.id}`).set(seller);
  assert.equal(del.status, 409);
  assert.equal(del.body.error.code, 'IN_USE');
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
  assert.equal(tooMany.body.error.code, 'BUSINESS_RULE');
  assert.match(tooMany.body.error.message, /ton kho/);

  await api.put(`/cart/items/${premium.id}`).set(lan).send({ quantity: 8 }).expect(200);
  // Thêm 1 món của shop khác: đơn shop này phải bị rollback cùng
  const cream = await variantBySku(api, 'P06-TC');
  await api.put(`/cart/items/${cream.id}`).set(lan).send({ quantity: 1 }).expect(200);

  // Người bán giảm tồn kho xuống 5 sau khi khách đã bỏ vào giỏ
  const seller = await login(api, 'sound@example.com');
  await api.put(`/seller/variants/${premium.id}`).set(seller)
    .send({ label: 'Cao cấp', price: 790000, stockQuantity: 5 }).expect(200);

  const ordersBefore = (await api.get('/orders').set(lan)).body.length;
  const res = await api.post('/orders/checkout').set(lan).send({ addressId: LAN_ADDRESS });
  assert.equal(res.status, 400);
  assert.equal(res.body.error.code, 'BUSINESS_RULE');
  assert.match(res.body.error.message, /không đủ hàng \(còn 5, cần 8\)/);

  assert.equal((await api.get('/orders').set(lan)).body.length, ordersBefore);
  assert.equal(await stockOf('P01-CC'), 5);
  assert.equal(await stockOf('P06-TC'), 20);
  assert.equal((await api.get('/cart').set(lan)).body.shops.length, 2, 'giỏ hàng vẫn còn');
  await api.delete('/cart').set(lan).expect(204);
});

test('voucher không hợp lệ ở một shop → rollback mọi đơn trong lần đặt', async () => {
  const headphones = await variantBySku(api, 'P01-TC');
  const shirt = await variantBySku(api, 'P07-TC');
  await api.put(`/cart/items/${headphones.id}`).set(lan).send({ quantity: 1 }).expect(200);
  await api.put(`/cart/items/${shirt.id}`).set(lan).send({ quantity: 1 }).expect(200);
  const before = (await api.get('/orders').set(lan)).body.length;

  // MOC10 của Mộc Studio (shop 2) dùng cho Sound House (shop 1) → trigger chặn
  const res = await api.post('/orders/checkout').set(lan).send({ addressId: LAN_ADDRESS, voucherCodes: { 1: 'MOC10' } });
  assert.equal(res.status, 400);
  assert.match(res.body.error.message, /không áp dụng cho shop này/);
  const unknown = await api.post('/orders/checkout').set(lan).send({ addressId: LAN_ADDRESS, voucherCodes: { 2: 'XYZ' } });
  assert.equal(unknown.status, 400);
  const badMethod = await api.post('/orders/checkout').set(lan).send({ addressId: LAN_ADDRESS, paymentMethods: { 1: 'bitcoin' } });
  assert.equal(badMethod.status, 400);

  // Voucher hết hạn (admin sửa ngày) → không dùng được
  const voucher = (await api.get('/admin/vouchers').set(admin)).body.find((v) => v.code === 'MOCMARKET20K');
  await api.put(`/admin/vouchers/${voucher.id}`).set(admin).send({
    ...voucher, startAt: '2025-01-01T00:00:00Z', endAt: '2025-02-01T00:00:00Z',
  }).expect(200);
  const expired = await api.post('/orders/checkout').set(lan).send({ addressId: LAN_ADDRESS, voucherCodes: { 1: 'MOCMARKET20K' } });
  assert.equal(expired.status, 400);
  assert.match(expired.body.error.message, /không trong thời gian hiệu lực/);
  const validate = await api.post('/vouchers/validate').set(lan).send({ code: 'MOCMARKET20K', shopId: 1, subtotal: 900000 });
  assert.match(validate.body.error.message, /không trong thời gian hiệu lực/);
  assert.ok(!(await api.get('/vouchers')).body.some((v) => v.code === 'MOCMARKET20K'));

  assert.equal((await api.get('/orders').set(lan)).body.length, before);
  assert.equal((await api.get('/cart').set(lan)).body.shops.length, 2);
  await api.delete('/cart').set(lan).expect(204);
});

test('giỏ trống hoặc địa chỉ của người khác → lỗi', async () => {
  const empty = await api.post('/orders/checkout').set(lan).send({ addressId: LAN_ADDRESS });
  assert.equal(empty.status, 400);
  assert.equal(empty.body.error.message, 'Giỏ hàng trống');

  const minhanh = await login(api, 'minhanh@example.com');
  const tote = await variantBySku(api, 'P02-CC');
  await api.put(`/cart/items/${tote.id}`).set(minhanh).send({ quantity: 1 }).expect(200);
  const other = await api.post('/orders/checkout').set(minhanh).send({ addressId: LAN_ADDRESS });
  assert.equal(other.status, 400);
  assert.equal(other.body.error.code, 'BUSINESS_RULE');
  assert.match(other.body.error.message, /khong thuoc tai khoan/);
  assert.equal((await api.post('/orders/checkout').set(minhanh).send({ addressId: 5 })).status, 400);
});

test('hủy đơn: hoàn kho, hoàn lượt voucher, thanh toán pending → failed', async () => {
  assert.equal(await usedCount('MOC10'), 1);
  const [order] = (await api.get('/orders?status=pending').set(lan)).body.filter((o) => o.shopId === 2);
  const res = await api.post(`/orders/${order.id}/cancel`).set(lan).send({ reason: 'Đổi ý' });
  assert.equal(res.status, 200);
  assert.equal(res.body.status, 'cancelled');
  assert.equal(res.body.payments[0].status, 'failed');

  assert.equal(await stockOf('P02-TC'), 19);
  assert.equal(await usedCount('MOC10'), 0);
  assert.ok((await api.get('/orders?status=cancelled').set(lan)).body.some((o) => o.id === order.id));

  // Hủy lần nữa → báo lỗi
  const again = await api.post(`/orders/${order.id}/cancel`).set(lan);
  assert.equal(again.status, 400);
  assert.equal(again.body.error.message, 'Đơn hàng đã ở trạng thái "Đã hủy"');
  // Đơn đã hủy không thanh toán được
  assert.equal((await api.post(`/orders/${order.id}/pay`).set(lan)).status, 400);

  // Người khác không xem/hủy được đơn này
  const minhanh = await login(api, 'minhanh@example.com');
  assert.equal((await api.get(`/orders/${order.id}`).set(minhanh)).status, 404);
  assert.equal((await api.post(`/orders/${order.id}/cancel`).set(minhanh)).status, 404);
  assert.equal((await api.get('/orders?status=abc').set(lan)).status, 400);

  // Kiểm tra trực tiếp trong database: trạng thái lưu dạng 'Canceled'
  const [row] = await sql('SELECT order_status FROM orders WHERE order_id = $1', [order.id]);
  assert.equal(row.order_status, 'Canceled');
});
