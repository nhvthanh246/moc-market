// Đổi qua lại giữa mã trạng thái dùng trong API (giữ như cũ) và giá trị lưu trong database.
// Database (docs/database/01_schema.sql) dùng 'Pending confirmation', 'In Transit', 'COD', 'e-wallet', 'success'...
const { badRequest } = require('./errors');

// Trạng thái đơn hàng: API → DB
const ORDER_STATUS_TO_DB = {
  pending: 'Pending confirmation',
  confirmed: 'Confirmed',
  shipping: 'In Transit',
  delivered: 'Delivered',
  completed: 'Completed',
  cancelled: 'Canceled',
  failed: 'Failed', // giao hàng thất bại
};

// Phương thức thanh toán: API → DB
const PAYMENT_METHOD_TO_DB = {
  cod: 'COD',
  bank_transfer: 'bank_transfer',
  e_wallet: 'e-wallet',
  card: 'card',
};

// Trạng thái thanh toán: API → DB
const PAYMENT_STATUS_TO_DB = {
  pending: 'pending',
  succeeded: 'success',
  failed: 'failed',
};

const invert = (map) => Object.fromEntries(Object.entries(map).map(([k, v]) => [v, k]));
const ORDER_STATUS_FROM_DB = invert(ORDER_STATUS_TO_DB);
const PAYMENT_METHOD_FROM_DB = invert(PAYMENT_METHOD_TO_DB);
const PAYMENT_STATUS_FROM_DB = invert(PAYMENT_STATUS_TO_DB);

// Đọc ?status= trong API (vd 'pending') → giá trị DB; sai → 400
function orderStatusToDb(apiStatus) {
  const value = ORDER_STATUS_TO_DB[apiStatus];
  if (!value) {
    throw badRequest(`Trạng thái đơn không hợp lệ: ${apiStatus}. Chọn một trong: ${Object.keys(ORDER_STATUS_TO_DB).join(', ')}`);
  }
  return value;
}

function paymentMethodToDb(apiMethod) {
  const value = PAYMENT_METHOD_TO_DB[apiMethod];
  if (!value) {
    throw badRequest(`Phương thức thanh toán không hợp lệ: ${apiMethod}. Chọn một trong: ${Object.keys(PAYMENT_METHOD_TO_DB).join(', ')}`);
  }
  return value;
}

const orderStatusFromDb = (v) => ORDER_STATUS_FROM_DB[v] || v;
const paymentMethodFromDb = (v) => PAYMENT_METHOD_FROM_DB[v] || v;
const paymentStatusFromDb = (v) => PAYMENT_STATUS_FROM_DB[v] || v;

// Tiền NUMERIC(12,2) → số nguyên VND
const money = (v) => (v === null || v === undefined ? null : Math.round(Number(v)));

module.exports = {
  ORDER_STATUS_TO_DB, PAYMENT_METHOD_TO_DB,
  orderStatusToDb, orderStatusFromDb, paymentMethodToDb, paymentMethodFromDb, paymentStatusFromDb, money,
};
