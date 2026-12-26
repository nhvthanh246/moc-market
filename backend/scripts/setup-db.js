// Cách dùng:
//   npm run db:setup   → tạo database (nếu chưa có), tạo schema ecommerce, chạy
//                        docs/database/01_schema.sql … 05_indexes.sql rồi db/seed.sql
//   npm run db:reset   → xóa schema ecommerce cũ rồi làm lại từ đầu (MẤT DỮ LIỆU)
//   node scripts/setup-db.js --reset --no-seed       → chỉ tạo bảng, không có dữ liệu mẫu
//   node scripts/setup-db.js --reset --no-create-db  → database đã có sẵn (tài khoản không có quyền CREATEDB)
const config = require('../src/config');
const { setupDatabase } = require('../src/db-setup');

const args = process.argv.slice(2);

setupDatabase(config.databaseUrl, {
  reset: args.includes('--reset'),
  seed: !args.includes('--no-seed'),
  createDatabase: !args.includes('--no-create-db'),
  log: (msg) => console.log('✔ ' + msg),
})
  .then(() => console.log('Xong! Database sẵn sàng.'))
  .catch((err) => {
    console.error('Lỗi: ' + err.message);
    process.exit(1);
  });
