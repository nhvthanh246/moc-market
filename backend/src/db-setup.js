// Tạo database (nếu chưa có), tạo schema ecommerce, chạy 5 file SQL của database rồi seed.sql.
// Dùng bởi scripts/setup-db.js và bộ test.
//
// Thứ tự (docs/database, KHÔNG sửa các file này):
//   01_schema.sql → 02_views.sql → 03_functions.sql → 04_triggers.sql → 05_indexes.sql
// rồi backend/db/seed.sql (dữ liệu mẫu).
const fs = require('node:fs');
const path = require('node:path');
const { Client } = require('pg');

const DATABASE_DIR = path.join(__dirname, '..', '..', 'docs', 'database');
const SQL_FILES = ['01_schema.sql', '02_views.sql', '03_functions.sql', '04_triggers.sql', '05_indexes.sql']
  .map((f) => path.join(DATABASE_DIR, f));
const SEED_FILE = path.join(__dirname, '..', 'db', 'seed.sql');

// Kết nối tới database "postgres" trên cùng server (để tạo/xóa database khác)
function adminUrl(databaseUrl) {
  const url = new URL(databaseUrl);
  const dbName = decodeURIComponent(url.pathname.slice(1));
  url.pathname = '/postgres';
  return { adminUrl: url.toString(), dbName };
}

async function createDatabaseIfMissing(databaseUrl) {
  const { adminUrl: url, dbName } = adminUrl(databaseUrl);
  const client = new Client({ connectionString: url });
  await client.connect();
  try {
    const exists = await client.query('SELECT 1 FROM pg_database WHERE datname = $1', [dbName]);
    if (exists.rowCount === 0) {
      await client.query(`CREATE DATABASE ${client.escapeIdentifier(dbName)} ENCODING 'UTF8' TEMPLATE template0`);
      return true;
    }
    return false;
  } finally {
    await client.end();
  }
}

async function dropDatabase(databaseUrl) {
  const { adminUrl: url, dbName } = adminUrl(databaseUrl);
  const client = new Client({ connectionString: url });
  await client.connect();
  try {
    await client.query(`DROP DATABASE IF EXISTS ${client.escapeIdentifier(dbName)} WITH (FORCE)`);
  } finally {
    await client.end();
  }
}

// reset = xóa schema ecommerce cũ trước (MẤT DỮ LIỆU).
// createDatabase = false khi tài khoản không có quyền CREATEDB (vd database trên cloud đã có sẵn).
async function setupDatabase(databaseUrl, { reset = false, seed = true, createDatabase = true, log = () => {} } = {}) {
  if (createDatabase) {
    const created = await createDatabaseIfMissing(databaseUrl);
    if (created) log('Đã tạo database mới');
  }

  const client = new Client({ connectionString: databaseUrl });
  await client.connect();
  try {
    const exists = await client.query("SELECT 1 FROM pg_namespace WHERE nspname = 'ecommerce'");
    if (exists.rowCount > 0) {
      if (!reset) throw new Error('Schema ecommerce đã tồn tại. Chạy "npm run db:reset" để xóa và tạo lại.');
      await client.query('DROP SCHEMA ecommerce CASCADE');
      log('Đã xóa schema ecommerce cũ');
    }
    await client.query('CREATE SCHEMA IF NOT EXISTS ecommerce');
    // Các file SQL không ghi tên schema: mọi bảng/view/function/trigger được tạo trong ecommerce.
    await client.query("SET search_path TO ecommerce; SET client_encoding = 'UTF8'; SET TimeZone = 'UTC'");
    log('Đã tạo schema ecommerce');

    const files = seed ? [...SQL_FILES, SEED_FILE] : SQL_FILES;
    for (const file of files) {
      await client.query(fs.readFileSync(file, 'utf8'));
      log('Đã chạy ' + path.relative(path.join(__dirname, '..', '..'), file).replaceAll('\\', '/'));
    }
  } finally {
    await client.end();
  }
}

module.exports = { setupDatabase, createDatabaseIfMissing, dropDatabase, SQL_FILES, SEED_FILE };
