// Đọc cấu hình từ file .env (nếu có) và biến môi trường.
const fs = require('node:fs');
const path = require('node:path');

const envFile = path.join(__dirname, '..', '.env');
if (fs.existsSync(envFile)) {
  process.loadEnvFile(envFile); // có sẵn trong Node 22, không cần thư viện dotenv
}

module.exports = {
  get databaseUrl() {
    return process.env.DATABASE_URL || 'postgres://postgres:postgres@localhost:5432/moc_market';
  },
  get jwtSecret() {
    // Trên server thật (production) bắt buộc có JWT_SECRET, không dùng khóa mặc định.
    if (!process.env.JWT_SECRET && process.env.NODE_ENV === 'production') {
      throw new Error('Thiếu biến môi trường JWT_SECRET');
    }
    return process.env.JWT_SECRET || 'dev-secret-chi-dung-khi-phat-trien';
  },
  jwtExpiresIn: process.env.JWT_EXPIRES_IN || '7d',
  port: Number(process.env.PORT) || 3000,
  searchPathFromRole: process.env.PG_SEARCH_PATH_FROM_ROLE === '1',
  poolMax: Number(process.env.PG_POOL_MAX) || 10,
};
