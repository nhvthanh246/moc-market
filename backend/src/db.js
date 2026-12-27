// Kết nối PostgreSQL dùng thư viện pg.
const { Pool, types } = require('pg');
const config = require('./config');

// pg trả bigint (int8) và numeric dưới dạng chuỗi; đổi sang số cho dễ dùng.
// (Tiền VND và id đều nằm trong giới hạn an toàn của số JavaScript.)
types.setTypeParser(20, (v) => Number(v));   // bigint
types.setTypeParser(1700, (v) => Number(v)); // numeric (tiền NUMERIC(12,2), tỉ lệ hoa hồng NUMERIC(5,4))
// Cột TIMESTAMP (không có múi giờ) được lưu theo giờ UTC: kết nối đặt TimeZone = UTC,
// nên đọc ra cũng hiểu là giờ UTC (mặc định pg hiểu là giờ máy chạy Node).
types.setTypeParser(1114, (v) => new Date(v.replace(' ', 'T') + 'Z'));
types.setTypeParser(1082, (v) => v); // DATE giữ nguyên chuỗi 'YYYY-MM-DD' (kết quả các hàm báo cáo)

let pool = null;

function getPool() {
  if (!pool) {
    pool = new Pool({
      connectionString: config.databaseUrl,
      // Mọi bảng nằm trong schema ecommerce; giờ lưu theo UTC. Một số connection pooler trên cloud
      // (Supabase) không nhận tham số này; khi đó đặt PG_SEARCH_PATH_FROM_ROLE=1 và cấu hình
      // cho tài khoản database (ALTER ROLE ... SET search_path / SET TimeZone, xem db/cloud-role.sql).
      ...(config.searchPathFromRole ? {} : { options: '-c search_path=ecommerce -c TimeZone=UTC' }),
      // Serverless: mỗi instance chỉ cần ít kết nối.
      max: config.poolMax,
    });
  }
  return pool;
}

// Chạy một câu SQL, trả về mảng dòng.
async function query(sql, params) {
  const result = await getPool().query(sql, params);
  return result.rows;
}

// Lấy một dòng (hoặc null).
async function queryOne(sql, params) {
  const rows = await query(sql, params);
  return rows[0] || null;
}

// Chạy nhiều câu SQL trong một transaction: lỗi ở bất kỳ đâu → ROLLBACK toàn bộ.
// Ví dụ: await withTransaction(async (client) => { await client.query(...); });
async function withTransaction(work) {
  const client = await getPool().connect();
  try {
    await client.query('BEGIN');
    const result = await work(client);
    await client.query('COMMIT');
    return result;
  } catch (err) {
    await client.query('ROLLBACK');
    throw err;
  } finally {
    client.release();
  }
}

async function close() {
  if (pool) {
    await pool.end();
    pool = null;
  }
}

module.exports = { query, queryOne, withTransaction, close, getPool };
