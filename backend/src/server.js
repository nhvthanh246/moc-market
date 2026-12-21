// Điểm khởi chạy server: npm start
const config = require('./config');
const { createApp } = require('./app');

const app = createApp();
app.listen(config.port, () => {
  console.log(`Mộc Market API đang chạy tại http://localhost:${config.port}`);
  console.log(`Từ Android emulator, gọi http://10.0.2.2:${config.port}`);
});
