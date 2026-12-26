// Luồng xử lý đơn: xác nhận → giao (bắt buộc mã vận đơn) → đã giao → hoàn thành (COD phải thu tiền trước)
// → chấm sao 1 lần (fn_review_item); giao thất bại hoàn kho; từ chối đơn; thống kê người bán có hoa hồng.
const { test, before, after } = require('node:test');
const assert = require('node:assert/strict');
const { startTestApp, stopTestApp, login, variantBySku, sql } = require('./helpers');

let ctx, api, lan, seller, admin, orderId, variantId, ghn;
const ADDRESS = '45 Lê Lợi, Quận Hải Châu, Đà Nẵng';

async function placeOrder(sku, quantity = 1, paymentMethods = {}) {
  const v = await variantBySku(api, sku);
  await api.put(`/cart/items/${v.id}`).set(lan).send({ quantity }).expect(200);
  const res = await api.post('/orders/checkout').set(lan).send({ addressId: ADDRESS, paymentMethods });
  assert.equal(res.status, 201, JSON.stringify(res.body));
  return { order: res.body.orders[0], variant: v };
}

before(async () => {
  ctx = await startTestApp();
  api = ctx.api;
  lan = await login(api, 'lan@example.com');
  seller = await login(api, 'minhanh@example.com'); // chủ Mộc Studio (shop 2)
  admin = await login(api, 'admin@example.com');
  await api.post('/addresses').set(lan).send({ addressLine: ADDRESS }).expect(201);
  ghn = (await api.get('/carriers')).body.find((c) => c.name === 'GHN');

  const { order, variant } = await placeOrder('P07-CC'); // Áo sơ mi Linen – Cao cấp, COD
  orderId = order.id;
  variantId = variant.id;
});
after(() => stopTestApp(ctx));

test('đơn vị vận chuyển: { id, name }', async () => {
  const carriers = (await api.get('/carriers')).body;
  assert.deepEqual(carriers.map((c) => c.name), ['GHN', 'GHTK', 'Viettel Post']);
  assert.deepEqual(Object.keys(carriers[0]).sort(), ['id', 'name']);
});

test('người bán thấy đơn chờ xác nhận của shop mình; shop khác không thấy', async () => {
  const pending = await api.get('/seller/orders?status=pending').set(seller);
  assert.equal(pending.status, 200);
  assert.ok(pending.body.some((o) => o.id === orderId));

  const other = await login(api, 'sound@example.com');
  assert.equal((await api.post(`/seller/orders/${orderId}/confirm`).set(other)).status, 404);
  assert.ok(!(await api.get('/seller/orders').set(other)).body.some((o) => o.id === orderId));
});

test('không nhảy cóc trạng thái; thông báo trạng thái bằng tiếng Việt', async () => {
  const deliver = await api.post(`/seller/orders/${orderId}/deliver`).set(seller);
  assert.equal(deliver.status, 400);
  assert.equal(deliver.body.error.code, 'BUSINESS_RULE');
  assert.match(deliver.body.error.message, /từ "Chờ xác nhận" sang "Đã giao"/);

  const ship = await api.post(`/seller/orders/${orderId}/ship`).set(seller).send({ carrierId: ghn.id, trackingCode: 'X1' });
  assert.equal(ship.status, 400);
  assert.match(ship.body.error.message, /sang "Đang giao"/);

  const complete = await api.post(`/orders/${orderId}/complete`).set(lan);
  assert.equal(complete.status, 400);
  const fail = await api.post(`/seller/orders/${orderId}/fail`).set(seller);
  assert.equal(fail.status, 400);
  assert.match(fail.body.error.message, /sang "Giao thất bại"/);

  const rate = await api.post(`/orders/${orderId}/items/${variantId}/rating`).set(lan).send({ stars: 5 });
  assert.equal(rate.status, 400);
  assert.match(rate.body.error.message, /Chỉ được chấm sao khi đơn \d+ đã hoàn thành/);
  const comment = await api.post(`/orders/${orderId}/items/${variantId}/reviews`).set(lan).send({ comment: 'Sớm quá' });
  assert.equal(comment.status, 400);
  assert.match(comment.body.error.message, /Chỉ được bình luận khi đơn \d+ đã hoàn thành/);
});

test('xác nhận → bàn giao vận chuyển (bắt buộc mã vận đơn) → đã giao → khách xác nhận hoàn thành', async () => {
  const confirmed = await api.post(`/seller/orders/${orderId}/confirm`).set(seller);
  assert.equal(confirmed.status, 200);
  assert.equal(confirmed.body.status, 'confirmed');
  assert.equal((await api.post(`/seller/orders/${orderId}/confirm`).set(seller)).status, 400);

  const noCode = await api.post(`/seller/orders/${orderId}/ship`).set(seller).send({ carrierId: ghn.id });
  assert.equal(noCode.status, 400);
  const badCarrier = await api.post(`/seller/orders/${orderId}/ship`).set(seller).send({ carrierId: 999, trackingCode: 'A1' });
  assert.equal(badCarrier.status, 400);
  // Mã vận đơn phải duy nhất (seed đã dùng GHN00000001)
  const dupCode = await api.post(`/seller/orders/${orderId}/ship`).set(seller).send({ carrierId: ghn.id, trackingCode: 'GHN00000001' });
  assert.equal(dupCode.status, 409);
  assert.equal(dupCode.body.error.message, 'Mã vận đơn đã tồn tại');

  const shipped = await api.post(`/seller/orders/${orderId}/ship`).set(seller)
    .send({ carrierId: ghn.id, trackingCode: 'GHN-TEST-001' });
  assert.equal(shipped.status, 200);
  assert.equal(shipped.body.status, 'shipping');
  assert.deepEqual(shipped.body.shipment, { carrierId: ghn.id, carrierName: 'GHN', trackingCode: 'GHN-TEST-001' });

  // Đang giao thì khách không hủy được, người bán không từ chối được
  const cancel = await api.post(`/orders/${orderId}/cancel`).set(lan);
  assert.equal(cancel.status, 400);
  assert.match(cancel.body.error.message, /từ "Đang giao" sang "Đã hủy"/);
  assert.equal((await api.post(`/seller/orders/${orderId}/reject`).set(seller)).status, 400);
  // Đã bàn giao thì không đổi mã vận đơn được nữa
  assert.equal((await api.post(`/seller/orders/${orderId}/ship`).set(seller).send({ carrierId: ghn.id, trackingCode: 'NEW' })).status, 400);

  const delivered = await api.post(`/seller/orders/${orderId}/deliver`).set(seller);
  assert.equal(delivered.body.status, 'delivered');
  assert.equal(delivered.body.payments[0].status, 'pending', 'COD chưa thu tiền');

  const completed = await api.post(`/orders/${orderId}/complete`).set(lan);
  assert.equal(completed.status, 200);
  assert.equal(completed.body.status, 'completed');
  assert.equal(completed.body.payments[0].method, 'cod');
  assert.equal(completed.body.payments[0].status, 'succeeded', 'COD được ghi nhận đã thu tiền trước khi hoàn thành');
  assert.equal((await api.post(`/orders/${orderId}/complete`).set(lan)).status, 400);
});

test('chấm sao một lần (fn_review_item), bình luận nhiều lần', async () => {
  const bad = await api.post(`/orders/${orderId}/items/${variantId}/rating`).set(lan).send({ rating: 6 });
  assert.equal(bad.status, 400);

  const rate = await api.post(`/orders/${orderId}/items/${variantId}/rating`).set(lan).send({ rating: 4 });
  assert.equal(rate.status, 200);
  assert.deepEqual(rate.body, { orderId, variantId, rating: 4 });
  const again = await api.post(`/orders/${orderId}/items/${variantId}/rating`).set(lan).send({ stars: 5 });
  assert.equal(again.status, 400);
  assert.match(again.body.error.message, /đã được chấm sao/);

  const c1 = await api.post(`/orders/${orderId}/items/${variantId}/reviews`).set(lan).send({ comment: 'Vải mát' });
  assert.equal(c1.status, 201);
  assert.equal(c1.body.comment, 'Vải mát');
  assert.equal(c1.body.orderId, orderId);
  assert.equal(typeof c1.body.id, 'number');
  await api.post(`/orders/${orderId}/items/${variantId}/reviews`).set(lan).send({ comment: 'Giặt không nhăn' }).expect(201);
  const empty = await api.post(`/orders/${orderId}/items/${variantId}/reviews`).set(lan).send({ comment: '  ' });
  assert.equal(empty.status, 400);
  // Món không có trong đơn / đơn của người khác
  assert.equal((await api.post(`/orders/${orderId}/items/1/rating`).set(lan).send({ stars: 5 })).status, 404);
  assert.equal((await api.post(`/orders/${orderId}/items/${variantId}/rating`).set(seller).send({ stars: 5 })).status, 404);

  const order = await api.get(`/orders/${orderId}`).set(lan);
  assert.equal(order.body.items[0].rating, 4);

  const product = await api.get('/products/7');
  assert.equal(product.body.ratingCount, 1);
  assert.equal(product.body.avgRating, 4);
  assert.equal(product.body.ratingBreakdown[4], 1);
  assert.equal(product.body.soldCount, 1);
  const reviews = await api.get('/products/7/reviews');
  assert.equal(reviews.body.items.length, 2);
  assert.equal(reviews.body.items[0].customerName, 'Trần Thị Lan');
  assert.equal(reviews.body.items[0].comment, 'Giặt không nhăn');
  assert.equal(reviews.body.items[0].variantLabel, 'Cao cấp');
  assert.equal(reviews.body.items[0].rating, 4);
});

test('giao hàng thất bại: hoàn kho, thanh toán COD chờ → thất bại, không chuyển tiếp được', async () => {
  const stockBefore = (await variantBySku(api, 'P02-CC')).stockQuantity;
  const { order } = await placeOrder('P02-CC', 2);
  assert.equal((await variantBySku(api, 'P02-CC')).stockQuantity, stockBefore - 2);

  await api.post(`/seller/orders/${order.id}/confirm`).set(seller).expect(200);
  await api.post(`/seller/orders/${order.id}/ship`).set(seller).send({ carrierId: ghn.id, trackingCode: 'GHN-FAIL-1' }).expect(200);
  const failed = await api.post(`/seller/orders/${order.id}/fail`).set(seller);
  assert.equal(failed.status, 200);
  assert.equal(failed.body.status, 'failed');
  assert.equal(failed.body.payments[0].status, 'failed');
  assert.equal(failed.body.shipment.trackingCode, 'GHN-FAIL-1');
  assert.equal((await variantBySku(api, 'P02-CC')).stockQuantity, stockBefore);

  assert.equal((await api.post(`/seller/orders/${order.id}/deliver`).set(seller)).status, 400);
  assert.equal((await api.post(`/seller/orders/${order.id}/fail`).set(seller)).status, 400);
  assert.ok((await api.get('/seller/orders?status=failed').set(seller)).body.some((o) => o.id === order.id));
});

test('đơn thanh toán online chưa trả tiền: không hoàn thành được cho tới khi thanh toán', async () => {
  const { order } = await placeOrder('P02-TC', 1, { 2: 'card' });
  await api.post(`/seller/orders/${order.id}/confirm`).set(seller).expect(200);
  await api.post(`/seller/orders/${order.id}/ship`).set(seller).send({ carrierId: ghn.id, trackingCode: 'GHN-CARD-1' }).expect(200);
  await api.post(`/seller/orders/${order.id}/deliver`).set(seller).expect(200);

  const notPaid = await api.post(`/orders/${order.id}/complete`).set(lan);
  assert.equal(notPaid.status, 400);
  assert.match(notPaid.body.error.message, /chưa thanh toán thành công/);

  const paid = await api.post(`/orders/${order.id}/pay`).set(lan);
  assert.equal(paid.body.payments[0].status, 'succeeded');
  const done = await api.post(`/orders/${order.id}/complete`).set(lan);
  assert.equal(done.status, 200);
  assert.equal(done.body.status, 'completed');
});

test('hoa hồng được chụp lúc đặt hàng: đổi tỉ lệ danh mục không ảnh hưởng đơn cũ', async () => {
  const before = (await api.get(`/orders/${orderId}`).set(lan)).body.items[0].commissionRate;
  assert.equal(before, 0.05); // Thời trang 5%
  await api.put('/admin/categories/1').set(admin).send({ name: 'Thời trang', commissionRate: 0.1 }).expect(200);
  assert.equal((await api.get(`/orders/${orderId}`).set(lan)).body.items[0].commissionRate, 0.05);
  await api.put('/admin/categories/1').set(admin).send({ name: 'Thời trang', commissionRate: 0.05 }).expect(200);
});

test('người bán từ chối đơn (không cần lý do); thống kê shop có doanh thu và hoa hồng', async () => {
  const { order } = await placeOrder('P02-TC');
  const rejected = await api.post(`/seller/orders/${order.id}/reject`).set(seller).send({});
  assert.equal(rejected.status, 200);
  assert.equal(rejected.body.status, 'cancelled');

  const stats = await api.get('/seller/stats').set(seller);
  assert.equal(stats.status, 200);
  // Mộc Studio: seed (túi tote 189.000) + áo Linen cao cấp 399.000 + túi tote 189.000 (thẻ)
  const gross = 189000 + 399000 + 189000;
  assert.equal(stats.body.summary.grossRevenue, gross);
  assert.equal(stats.body.summary.completedOrders, 3);
  assert.equal(stats.body.summary.platformCommission, Math.round(189000 * 0.05 + 399000 * 0.05 + 189000 * 0.05));
  assert.equal(stats.body.summary.netRevenue, gross - stats.body.summary.platformCommission);
  assert.equal(stats.body.revenueByMonth[0].grossRevenue, gross);
  assert.match(stats.body.revenueByMonth[0].month, /^\d{4}-\d{2}$/);
  assert.equal(stats.body.revenueByDay.reduce((s, d) => s + d.revenue, 0), gross);
  assert.match(stats.body.revenueByDay[0].day, /^\d{4}-\d{2}-\d{2}$/);
  assert.equal(stats.body.bestSellers[0].name, 'Túi tote Everyday');
  assert.equal(stats.body.bestSellers[0].unitsSold, 2);
  assert.equal(stats.body.orderCounts.cancelled, 1);
  assert.equal(stats.body.orderCounts.failed, 1);
  assert.equal(stats.body.orderCounts.completed, 3);
  assert.equal(stats.body.summary.cancelledOrders, 1);
  assert.ok(stats.body.lowStock.every((v) => v.stockQuantity <= 5));

  // Trạng thái lưu trong DB theo giá trị mới
  const rows = await sql('SELECT DISTINCT order_status FROM orders WHERE shop_id = 2 ORDER BY 1');
  assert.deepEqual(rows.map((r) => r.order_status), ['Canceled', 'Completed', 'Failed']);
});
