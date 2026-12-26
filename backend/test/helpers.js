// Hỗ trợ test: mỗi file test tạo một database riêng (tên ngẫu nhiên), chạy 5 file SQL
// của docs/database (01_schema … 05_indexes) + db/seed.sql,
// rồi xóa database khi xong. Nhờ vậy test chạy lại bao nhiêu lần cũng cho cùng kết quả.
//
// Database server lấy từ TEST_DATABASE_URL (ưu tiên) hoặc DATABASE_URL — chỉ dùng phần
// host/port/user/password; tên database sẽ được thay bằng moc_test_<ngẫu nhiên>.
const supertest = require('supertest');
const config = require('../src/config'); // nạp .env trước
const { setupDatabase, dropDatabase } = require('../src/db-setup');

async function startTestApp() {
  const base = process.env.TEST_DATABASE_URL || config.databaseUrl;
  const url = new URL(base);
  url.pathname = `/moc_test_${process.pid}_${Date.now()}`;
  const databaseUrl = url.toString();

  await setupDatabase(databaseUrl, { reset: true });
  process.env.DATABASE_URL = databaseUrl; // db.js sẽ kết nối tới database test

  const { createApp } = require('../src/app');
  return { databaseUrl, api: supertest(createApp()) };
}

async function stopTestApp(ctx) {
  await require('../src/db').close();
  if (ctx) await dropDatabase(ctx.databaseUrl);
}

// Đăng nhập, trả về header Authorization
async function login(api, email, password = '123456') {
  const res = await api.post('/auth/login').send({ email, password });
  if (res.status !== 200) throw new Error(`Đăng nhập ${email} thất bại: ${JSON.stringify(res.body)}`);
  return { Authorization: `Bearer ${res.body.token}` };
}

// Tìm variant_id theo SKU (qua API chi tiết sản phẩm)
async function variantBySku(api, sku) {
  const list = await api.get('/products?size=100');
  for (const p of list.body.items) {
    const detail = await api.get(`/products/${p.id}`);
    const v = detail.body.variants.find((x) => x.sku === sku);
    if (v) return v;
  }
  throw new Error('Không thấy SKU ' + sku);
}

// Chạy SQL trực tiếp trên database test (để chuẩn bị dữ liệu mà API không có chức năng tương ứng)
async function sql(text, params) {
  return require('../src/db').query(text, params);
}

module.exports = { startTestApp, stopTestApp, login, variantBySku, sql };
