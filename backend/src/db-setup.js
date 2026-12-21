// Tạo database (nếu chưa có), chạy schema.sql + migrations + seed.sql.
// Dùng bởi scripts/setup-db.js và bộ test.
const fs = require('node:fs');
const path = require('node:path');
const { Client } = require('pg');

const SCHEMA_FILE = path.join(__dirname, '..', '..', 'docs', 'database', 'schema.sql');
const MIGRATIONS_DIR = path.join(__dirname, '..', 'db', 'migrations');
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

// Chạy các file SQL theo thứ tự. reset = xóa schema ecommerce cũ trước.
async function setupDatabase(databaseUrl, { reset = false, seed = true, log = () => {} } = {}) {
  const created = await createDatabaseIfMissing(databaseUrl);
  if (created) log('Đã tạo database mới');

  const client = new Client({ connectionString: databaseUrl });
  await client.connect();
  try {
    const exists = await client.query("SELECT 1 FROM pg_namespace WHERE nspname = 'ecommerce'");
    if (exists.rowCount > 0) {
      if (!reset) throw new Error('Schema ecommerce đã tồn tại. Chạy "npm run db:reset" để xóa và tạo lại.');
      await client.query('DROP SCHEMA ecommerce CASCADE');
      log('Đã xóa schema ecommerce cũ');
    }

    const files = [SCHEMA_FILE];
    const migrations = fs.readdirSync(MIGRATIONS_DIR).filter((f) => f.endsWith('.sql')).sort();
    files.push(...migrations.map((f) => path.join(MIGRATIONS_DIR, f)));
    if (seed) files.push(SEED_FILE);

    for (const file of files) {
      await client.query(fs.readFileSync(file, 'utf8'));
      log('Đã chạy ' + path.relative(path.join(__dirname, '..', '..'), file));
    }
  } finally {
    await client.end();
  }
}

module.exports = { setupDatabase, createDatabaseIfMissing, dropDatabase };
