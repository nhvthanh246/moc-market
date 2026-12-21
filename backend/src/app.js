// Tạo ứng dụng Express: gắn các route và middleware xử lý lỗi.
const path = require('node:path');
const express = require('express');
const { errorHandler, notFound } = require('./errors');

function createApp() {
  const app = express();
  app.use(express.json());
  // Express 5 để req.body = undefined khi không gửi body; đổi thành {} cho dễ dùng
  app.use((req, res, next) => {
    if (req.body === undefined) req.body = {};
    next();
  });

  // Ảnh sản phẩm: GET /images/product_headphones.jpg
  app.use('/images', express.static(path.join(__dirname, '..', 'public', 'images')));

  app.get('/', (req, res) => res.json({ name: 'Mộc Market API', status: 'ok' }));

  app.use(require('./routes/auth'));
  app.use(require('./routes/catalog'));
  app.use(require('./routes/addresses'));
  app.use(require('./routes/cart'));
  app.use(require('./routes/orders'));
  app.use(require('./routes/vouchers'));
  app.use(require('./routes/seller'));
  app.use(require('./routes/admin'));

  // Không khớp route nào
  app.use((req, res) => {
    throw notFound(`Không có API ${req.method} ${req.path}`);
  });
  app.use(errorHandler);
  return app;
}

// Vercel tự nhận diện Express và dùng file này làm điểm vào: cần xuất ra chính app.
// Vẫn giữ createApp cho test và server.js (const { createApp } = require('./app')).
const app = createApp();
app.createApp = createApp;
module.exports = app;
