// Điểm vào khi chạy trên Vercel (serverless): Vercel gọi app Express này cho mọi request.
// Chạy trên máy thì vẫn dùng `npm start` (src/server.js) như cũ.
const { createApp } = require('../src/app');

module.exports = createApp();
