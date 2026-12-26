// Danh mục, shop, tìm kiếm sản phẩm (fn_search_products), sản phẩm/biến thể/SKU của người bán.
const { test, before, after } = require('node:test');
const assert = require('node:assert/strict');
const { startTestApp, stopTestApp, login, variantBySku } = require('./helpers');

let ctx, api, admin, minhanh, sound, lan;
before(async () => {
  ctx = await startTestApp();
  api = ctx.api;
  admin = await login(api, 'admin@example.com');
  minhanh = await login(api, 'minhanh@example.com');
  sound = await login(api, 'sound@example.com');
  lan = await login(api, 'lan@example.com');
});
after(() => stopTestApp(ctx));

test('GET /categories: cây danh mục kèm tỉ lệ hoa hồng', async () => {
  const res = await api.get('/categories');
  assert.equal(res.status, 200);
  assert.deepEqual(res.body.map((c) => c.name), ['Thời trang', 'Điện tử', 'Nhà cửa', 'Làm đẹp']);
  const fashion = res.body[0];
  assert.equal(fashion.commissionRate, 0.05);
  assert.deepEqual(fashion.children.map((c) => [c.name, c.parentId, c.commissionRate]),
    [['Túi xách', 1, 0.05], ['Giày dép', 1, 0.04]]);
  assert.equal(res.body[1].children[0].name, 'Âm thanh');
});

test('GET /shops trả các shop đang hoạt động, không lộ email chủ shop, không có mô tả', async () => {
  const res = await api.get('/shops');
  assert.equal(res.status, 200);
  assert.deepEqual(res.body.map((s) => s.name), ['Sound House', 'Mộc Studio', 'Urban Store', 'Nhà Xinh', 'Pure Beauty']);
  assert.deepEqual(Object.keys(res.body[0]).sort(), ['id', 'name', 'status']);

  const detail = await api.get('/shops/1');
  assert.equal(detail.body.name, 'Sound House');
  assert.equal(detail.body.avgRating, 5);
  assert.equal(detail.body.ratingCount, 1);
  assert.equal(detail.body.productCount, 2);
});

test('GET /products kèm biến thể (SKU, nhãn = type, giá/tồn kho dạng số, ảnh theo biến thể)', async () => {
  const res = await api.get('/products?size=100');
  assert.equal(res.status, 200);
  assert.equal(res.body.items.length, 8);
  assert.equal(res.body.total, 8);
  for (const p of res.body.items) {
    assert.equal(p.variants.length, 2);
    assert.equal(typeof p.variants[0].price, 'number');
    assert.equal(typeof p.variants[0].stockQuantity, 'number');
    assert.ok(!('isActive' in p.variants[0]));
  }
  // Mặc định giống fn_search_products: bán chạy trước (seed đã bán tai nghe + túi tote)
  assert.deepEqual(res.body.items.slice(0, 2).map((p) => p.name), ['Tai nghe không dây Studio', 'Túi tote Everyday']);

  const headphones = res.body.items[0];
  assert.equal(headphones.imageUrl, '/images/product_headphones.jpg');
  assert.equal(headphones.minPrice, 690000);
  assert.equal(headphones.maxPrice, 790000);
  assert.equal(headphones.soldCount, 1);
  assert.equal(headphones.avgRating, 5);
  assert.deepEqual(headphones.variants.map((v) => [v.sku, v.label, v.price, v.stockQuantity, v.imageUrl]), [
    ['P01-TC', 'Tiêu chuẩn', 690000, 19, '/images/product_headphones.jpg'],
    ['P01-CC', 'Cao cấp', 790000, 8, '/images/product_headphones_premium.jpg'],
  ]);

  // Ảnh biến thể được server phục vụ
  await api.get('/images/product_headphones_premium.jpg').expect(200);
});

test('tìm kiếm: từ khóa, danh mục (cả danh mục con), khoảng giá biến thể, sao tối thiểu, shop, sắp xếp, phân trang', async () => {
  const names = async (query) => (await api.get(`/products?size=100&${query}`)).body.items.map((p) => p.name);

  assert.deepEqual(await names('q=TAI NGHE'), ['Tai nghe không dây Studio']);
  // "Thời trang" gồm cả Túi xách, Giày dép
  assert.deepEqual((await names('categoryId=1')).sort(), ['Giày sneaker Urban', 'Túi tote Everyday', 'Áo sơ mi Linen'].sort());
  // Có biến thể nằm trong khoảng giá (Cao cấp của túi tote = 289.000)
  assert.deepEqual((await names('minPrice=280000&maxPrice=300000')).sort(),
    ['Túi tote Everyday', 'Áo sơ mi Linen'].sort());
  assert.deepEqual((await names('minRating=5')).sort(), ['Tai nghe không dây Studio', 'Túi tote Everyday'].sort());
  assert.deepEqual((await names('shopId=1')).sort(), ['Máy ảnh Mini Retro', 'Tai nghe không dây Studio'].sort());
  assert.deepEqual((await names('sort=price_asc')).slice(0, 2), ['Túi tote Everyday', 'Bình giữ nhiệt Travel']);
  assert.equal((await names('sort=price_desc'))[0], 'Máy ảnh Mini Retro');

  const page2 = await api.get('/products?size=3&page=2');
  assert.equal(page2.body.items.length, 3);
  assert.equal(page2.body.total, 8);
  const page9 = await api.get('/products?size=3&page=9');
  assert.equal(page9.body.items.length, 0);
  assert.equal(page9.body.total, 8);

  assert.equal((await api.get('/products?minRating=abc')).status, 400);
  assert.equal((await api.get('/products?sort=abc')).status, 400);
});

test('chi tiết sản phẩm: biến thể, thống kê sao, bình luận', async () => {
  const res = await api.get('/products/1');
  assert.equal(res.status, 200);
  assert.equal(res.body.name, 'Tai nghe không dây Studio');
  assert.equal(res.body.shopName, 'Sound House');
  assert.equal(res.body.categoryName, 'Âm thanh');
  assert.equal(res.body.variants.length, 2);
  assert.deepEqual(res.body.ratingBreakdown, { 1: 0, 2: 0, 3: 0, 4: 0, 5: 1 });

  const reviews = await api.get('/products/1/reviews');
  assert.equal(reviews.body.items.length, 1);
  assert.equal(reviews.body.items[0].comment, 'Sản phẩm đúng mô tả, giao hàng nhanh.');
  assert.equal(reviews.body.items[0].customerName, 'Nguyễn Minh Anh');
  assert.equal(reviews.body.items[0].rating, 5);
  assert.equal((await api.get('/products/999')).status, 404);
});

test('người bán tạo sản phẩm: SKU tự sinh khi để trống, label → type, ảnh biến thể mặc định theo ảnh sản phẩm', async () => {
  const created = await api.post('/seller/products').set(minhanh).send({
    name: 'Mũ len', description: 'Ấm áp', categoryId: 1, imageUrl: '/images/product_tote_bag.jpg',
    variants: [
      { label: 'Đỏ - M', color: 'Đỏ', size: 'M', price: 120000, stockQuantity: 4 },
      { sku: 'MU-XANH-L', label: 'Xanh - L', color: 'Xanh', size: 'L', price: 130000, stockQuantity: 0, imageUrl: '/images/x.jpg' },
      { color: 'Vàng', price: 125000 },
    ],
  });
  assert.equal(created.status, 201, JSON.stringify(created.body));
  const p = created.body;
  assert.equal(p.status, 'active');
  assert.equal(p.minPrice, 120000);
  assert.equal(p.totalStock, 4);
  const [v1, v2, v3] = p.variants;
  assert.equal(v1.sku, `SP${p.id}-${v1.id}`);
  assert.equal(v1.label, 'Đỏ - M');
  assert.equal(v1.color, 'Đỏ');
  assert.equal(v1.size, 'M');
  assert.equal(v1.imageUrl, '/images/product_tote_bag.jpg');
  assert.equal(v2.sku, 'MU-XANH-L');
  assert.equal(v2.imageUrl, '/images/x.jpg');
  assert.equal(v3.label, 'Vàng');
  assert.equal(v3.stockQuantity, 0);
  assert.equal(p.imageUrl, '/images/product_tote_bag.jpg'); // MIN(image_url) của các biến thể

  // Thiếu biến thể / giá sai / SKU trùng
  assert.equal((await api.post('/seller/products').set(minhanh).send({ name: 'X', categoryId: 1, variants: [] })).status, 400);
  assert.equal((await api.post('/seller/products').set(minhanh).send({ name: 'X', categoryId: 1, variants: [{ label: 'a', price: 0 }] })).status, 400);
  const dupSku = await api.post(`/seller/products/${p.id}/variants`).set(minhanh).send({ sku: 'P01-TC', label: 'Trùng', price: 1000 });
  assert.equal(dupSku.status, 409);
  assert.equal(dupSku.body.error.message, 'Mã SKU đã tồn tại');
  const badCategory = await api.post('/seller/products').set(minhanh).send({ name: 'X', categoryId: 999, variants: [{ label: 'a', price: 1 }] });
  assert.equal(badCategory.status, 400);

  // Sửa ảnh sản phẩm = sửa ảnh mọi biến thể
  const updated = await api.put(`/seller/products/${p.id}`).set(minhanh)
    .send({ name: 'Mũ len mùa đông', description: null, categoryId: 1, imageUrl: '/images/product_cream.jpg' });
  assert.equal(updated.status, 200);
  assert.equal(updated.body.name, 'Mũ len mùa đông');
  assert.ok(updated.body.variants.every((v) => v.imageUrl === '/images/product_cream.jpg'));

  // Không gửi imageUrl: giữ nguyên ảnh các biến thể
  const keep = await api.put(`/seller/products/${p.id}`).set(minhanh).send({ name: 'Mũ len mùa đông', categoryId: 1 });
  assert.ok(keep.body.variants.every((v) => v.imageUrl === '/images/product_cream.jpg'));

  // Sửa biến thể: SKU để trống thì giữ nguyên
  const edited = await api.put(`/seller/variants/${v1.id}`).set(minhanh)
    .send({ label: 'Đỏ - M', color: 'Đỏ', size: 'M', price: 110000, stockQuantity: 9 });
  assert.equal(edited.status, 200);
  assert.equal(edited.body.sku, v1.sku);
  assert.equal(edited.body.price, 110000);
  assert.equal(edited.body.stockQuantity, 9);

  // Không còn API xóa sản phẩm (dùng ẩn / ngừng kinh doanh)
  assert.equal((await api.delete(`/seller/products/${p.id}`).set(minhanh)).status, 404);
  const discontinued = await api.post(`/seller/products/${p.id}/discontinue`).set(minhanh);
  assert.equal(discontinued.body.status, 'discontinued');
  assert.equal((await api.get(`/products/${p.id}`)).status, 404);
  assert.ok((await api.get('/seller/products?status=discontinued').set(minhanh)).body.some((x) => x.id === p.id));
});

test('xóa biến thể: bỏ khỏi giỏ khách; không xóa biến thể cuối cùng hoặc đã có trong đơn', async () => {
  const created = await api.post('/seller/products').set(minhanh).send({
    name: 'Khăn lụa', categoryId: 1,
    variants: [{ label: 'Hồng', price: 150000, stockQuantity: 3 }, { label: 'Trắng', price: 150000, stockQuantity: 3 }],
  });
  const [pink, white] = created.body.variants;
  await api.put(`/cart/items/${pink.id}`).set(lan).send({ quantity: 1 }).expect(200);

  await api.delete(`/seller/variants/${pink.id}`).set(minhanh).expect(204);
  assert.equal((await api.get('/cart').set(lan)).body.shops.length, 0, 'biến thể bị xóa không còn trong giỏ');

  const last = await api.delete(`/seller/variants/${white.id}`).set(minhanh);
  assert.equal(last.status, 400);
  assert.equal(last.body.error.code, 'BUSINESS_RULE');
  assert.match(last.body.error.message, /phải còn ít nhất 1 biến thể/);

  // P02-TC đã có trong đơn của seed
  const sold = await variantBySku(api, 'P02-TC');
  const inOrder = await api.delete(`/seller/variants/${sold.id}`).set(minhanh);
  assert.equal(inOrder.status, 409);
  assert.equal(inOrder.body.error.code, 'IN_USE');
  assert.match(inOrder.body.error.message, /đã có trong đơn hàng/);

  // Người bán khác không đụng được
  assert.equal((await api.delete(`/seller/variants/${white.id}`).set(sound)).status, 404);
  assert.equal((await api.put(`/seller/products/${created.body.id}`).set(sound).send({ categoryId: 1, name: 'Hack' })).status, 404);
});

test('GET /seller/products kèm mọi biến thể; /seller/shop có ownerEmail, không có mô tả', async () => {
  const shop = await api.get('/seller/shop').set(minhanh);
  assert.equal(shop.status, 200);
  assert.equal(shop.body.ownerEmail, 'minhanh@example.com');
  assert.equal(shop.body.name, 'Mộc Studio');
  assert.ok(!('description' in shop.body));

  const renamed = await api.put('/seller/shop').set(minhanh).send({ name: 'Mộc Studio 2' });
  assert.equal(renamed.body.name, 'Mộc Studio 2');
  await api.put('/seller/shop').set(minhanh).send({ name: 'Mộc Studio' }).expect(200);

  const list = await api.get('/seller/products').set(minhanh);
  assert.equal(list.status, 200);
  assert.ok(list.body.every((p) => p.shopId === 2 && p.variants.length >= 1));

  // Ẩn sản phẩm: khách không thấy, người bán vẫn thấy
  const tote = list.body.find((p) => p.name === 'Túi tote Everyday');
  await api.post(`/seller/products/${tote.id}/hide`).set(minhanh).expect(200);
  assert.ok(!(await api.get('/products?size=100')).body.items.some((p) => p.id === tote.id));
  assert.equal((await api.get(`/seller/products/${tote.id}`).set(minhanh)).body.status, 'hidden');
  // Sản phẩm ẩn không thêm vào giỏ được (fn_add_to_cart)
  const add = await api.put(`/cart/items/${tote.variants[0].id}`).set(lan).send({ quantity: 1 });
  assert.equal(add.status, 400);
  await api.post(`/seller/products/${tote.id}/show`).set(minhanh).expect(200);
});

test('admin: /admin/shops có ownerEmail; mở lại shop đã đóng', async () => {
  const shops = await api.get('/admin/shops').set(admin);
  const soundHouse = shops.body.find((s) => s.name === 'Sound House');
  assert.equal(soundHouse.ownerEmail, 'sound@example.com');
  assert.equal(soundHouse.productCount, 2);

  assert.equal((await api.post(`/admin/shops/${soundHouse.id}/reopen`).set(admin)).status, 400); // đang active
  assert.equal((await api.post(`/admin/shops/${soundHouse.id}/close`).set(admin)).body.status, 'closed');
  assert.ok(!(await api.get('/shops')).body.some((s) => s.id === soundHouse.id));
  assert.equal((await api.get('/seller/products').set(sound)).status, 403);

  const reopened = await api.post(`/admin/shops/${soundHouse.id}/reopen`).set(admin);
  assert.equal(reopened.status, 200);
  assert.equal(reopened.body.status, 'active');
  assert.ok((await api.get('/shops')).body.some((s) => s.id === soundHouse.id));
  assert.equal((await api.post(`/admin/shops/${soundHouse.id}/reopen`).set(admin)).status, 400);
});
