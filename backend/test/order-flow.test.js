const { test, before, after } = require('node:test');
const assert = require('node:assert/strict');
const { startTestApp, stopTestApp, login, variantBySku } = require('./helpers');

let ctx, api, lan, seller, orderId, variantId;
before(async () => {
  ctx = await startTestApp();
  api = ctx.api;
  lan = await login(api, 'lan@example.com');
  seller = await login(api, 'minhanh@example.com'); // chủ Mộc Studio (shop 2)

  const shirt = await variantBySku(api, 'P07-CC');
  variantId = shirt.id;
  await api.put(`/cart/items/${variantId}`).set(lan).send({ quantity: 1 }).expect(200);
  const addresses = await api.get('/addresses').set(lan);
  const res = await api.post('/orders/checkout').set(lan).send({ addressId: addresses.body[0].id }).expect(201);
  orderId = res.body.orders[0].id;
});
after(() => stopTestApp(ctx));

test('người bán thấy đơn chờ xác nhận của shop mình; shop khác không thấy', async () => {
  const pending = await api.get('/seller/orders?status=pending').set(seller);
  assert.equal(pending.status, 200);
  assert.ok(pending.body.some((o) => o.id === orderId));

  const other = await login(api, 'sound@example.com');
  assert.equal((await api.post(`/seller/orders/${orderId}/confirm`).set(other)).status, 404);
  assert.ok(!(await api.get('/seller/orders').set(other)).body.some((o) => o.id === orderId));
});

test('không nhảy cóc trạng thái', async () => {
  const deliver = await api.post(`/seller/orders/${orderId}/deliver`).set(seller);
  assert.equal(deliver.status, 400);
  const complete = await api.post(`/orders/${orderId}/complete`).set(lan);
  assert.equal(complete.status, 400);
  const rate = await api.post(`/orders/${orderId}/items/${variantId}/rating`).set(lan).send({ rating: 5 });
  assert.equal(rate.status, 400);
  assert.equal(rate.body.error.message, 'Chỉ được đánh giá đơn đã hoàn thành');
});

test('xác nhận → bàn giao vận chuyển → đã giao → khách xác nhận hoàn thành', async () => {
  const confirmed = await api.post(`/seller/orders/${orderId}/confirm`).set(seller);
  assert.equal(confirmed.status, 200);
  assert.equal(confirmed.body.status, 'confirmed');

  const noCode = await api.post(`/seller/orders/${orderId}/ship`).set(seller).send({ carrierId: 1 });
  assert.equal(noCode.status, 400);

  const carriers = await api.get('/carriers');
  const ghn = carriers.body.find((c) => c.name === 'GHN');
  const shipped = await api.post(`/seller/orders/${orderId}/ship`).set(seller)
    .send({ carrierId: ghn.id, trackingCode: 'GHN-TEST-001' });
  assert.equal(shipped.status, 200);
  assert.equal(shipped.body.status, 'shipping');
  assert.equal(shipped.body.shipment.trackingCode, 'GHN-TEST-001');
  assert.equal(shipped.body.shipment.carrierName, 'GHN');

  // Đang giao thì khách không hủy được
  assert.equal((await api.post(`/orders/${orderId}/cancel`).set(lan)).status, 400);

  const delivered = await api.post(`/seller/orders/${orderId}/deliver`).set(seller);
  assert.equal(delivered.body.status, 'delivered');
  assert.ok(delivered.body.shipment.deliveredAt);

  const completed = await api.post(`/orders/${orderId}/complete`).set(lan);
  assert.equal(completed.status, 200);
  assert.equal(completed.body.status, 'completed');
  assert.ok(completed.body.completedAt);
  assert.equal(completed.body.payments[0].status, 'succeeded', 'COD được đánh dấu đã thu tiền');
});

test('chấm sao một lần, bình luận nhiều lần', async () => {
  const bad = await api.post(`/orders/${orderId}/items/${variantId}/rating`).set(lan).send({ rating: 6 });
  assert.equal(bad.status, 400);

  const rate = await api.post(`/orders/${orderId}/items/${variantId}/rating`).set(lan).send({ rating: 4 });
  assert.equal(rate.status, 200);
  const again = await api.post(`/orders/${orderId}/items/${variantId}/rating`).set(lan).send({ rating: 5 });
  assert.equal(again.status, 400);
  assert.match(again.body.error.message, /đã được chấm sao/);

  await api.post(`/orders/${orderId}/items/${variantId}/reviews`).set(lan).send({ comment: 'Vải mát' }).expect(201);
  await api.post(`/orders/${orderId}/items/${variantId}/reviews`).set(lan).send({ comment: 'Giặt không nhăn' }).expect(201);
  const empty = await api.post(`/orders/${orderId}/items/${variantId}/reviews`).set(lan).send({ comment: '  ' });
  assert.equal(empty.status, 400);

  const product = await api.get('/products/7');
  assert.equal(product.body.ratingCount, 1);
  assert.equal(product.body.avgRating, 4);
  assert.equal(product.body.ratingBreakdown[4], 1);
  const reviews = await api.get('/products/7/reviews');
  assert.equal(reviews.body.items.length, 2);
  assert.equal(reviews.body.items[0].customerName, 'Trần Thị Lan');
});

test('người bán từ chối đơn phải có lý do; thống kê có doanh thu', async () => {
  const tote = await variantBySku(api, 'P02-TC');
  await api.put(`/cart/items/${tote.id}`).set(lan).send({ quantity: 1 }).expect(200);
  const addresses = await api.get('/addresses').set(lan);
  const res = await api.post('/orders/checkout').set(lan).send({ addressId: addresses.body[0].id }).expect(201);
  const id = res.body.orders[0].id;

  assert.equal((await api.post(`/seller/orders/${id}/reject`).set(seller).send({})).status, 400);
  const rejected = await api.post(`/seller/orders/${id}/reject`).set(seller).send({ reason: 'Hết hàng' });
  assert.equal(rejected.body.status, 'cancelled');
  assert.match(rejected.body.cancelReason, /Hết hàng/);

  const stats = await api.get('/seller/stats').set(seller);
  assert.equal(stats.status, 200);
  assert.ok(stats.body.revenueByMonth[0].grossRevenue >= 189000 + 399000);
  assert.ok(stats.body.bestSellers.length >= 2);
  assert.equal(stats.body.orderCounts.cancelled, 1);
});
