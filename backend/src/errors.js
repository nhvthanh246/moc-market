// Lỗi có mã HTTP + mã lỗi + thông báo tiếng Việt.
// Mọi lỗi trả về client đều có dạng: { "error": { "code": "...", "message": "..." } }
class AppError extends Error {
  constructor(status, code, message) {
    super(message);
    this.status = status;
    this.code = code;
  }
}

const badRequest = (message) => new AppError(400, 'BAD_REQUEST', message);
const unauthorized = (message = 'Bạn cần đăng nhập') => new AppError(401, 'UNAUTHORIZED', message);
const forbidden = (message = 'Bạn không có quyền thực hiện thao tác này') => new AppError(403, 'FORBIDDEN', message);
const notFound = (message = 'Không tìm thấy dữ liệu') => new AppError(404, 'NOT_FOUND', message);
const conflict = (message) => new AppError(409, 'CONFLICT', message);

// Thông báo dễ hiểu cho các ràng buộc PK / UNIQUE / CHECK trong docs/database/01_schema.sql
const CONSTRAINT_MESSAGES = {
  uq_accounts_username: 'Tên đăng nhập đã được sử dụng',
  uq_accounts_email: 'Email đã được sử dụng',
  uq_accounts_phone: 'Số điện thoại đã được sử dụng',
  pk_addresses: 'Địa chỉ này đã có trong sổ địa chỉ',
  uq_shops_owner: 'Mỗi tài khoản chỉ được mở một gian hàng',
  chk_categories_parent: 'Danh mục không thể là cha của chính nó',
  chk_categories_commission: 'Tỉ lệ hoa hồng phải từ 0 đến 1',
  uq_variants_sku: 'Mã SKU đã tồn tại',
  chk_variants_price: 'Giá phải lớn hơn 0',
  chk_variants_stock: 'Tồn kho không được âm',
  chk_cart_items_qty: 'Số lượng phải lớn hơn 0',
  uq_vouchers_code: 'Mã voucher đã tồn tại',
  chk_vouchers_period: 'Ngày kết thúc phải sau ngày bắt đầu',
  chk_vouchers_min_order: 'Giá trị đơn tối thiểu không được âm',
  chk_vouchers_limit: 'Số lượt sử dụng phải lớn hơn 0',
  chk_vouchers_used: 'Số lượt sử dụng không được nhỏ hơn số lượt đã dùng',
  chk_vouchers_discount: 'Giá trị giảm phải lớn hơn 0',
  uq_shipments_name: 'Tên đơn vị vận chuyển đã tồn tại',
  uq_orders_tracking_code: 'Mã vận đơn đã tồn tại',
  chk_orders_shipment_required: 'Đơn đang giao phải có đơn vị vận chuyển và mã vận đơn',
  chk_order_items_rating: 'Số sao phải từ 1 đến 5',
};

// Tên tiếng Việt của trạng thái đơn (theo mã trong API)
const ORDER_STATUS_VI = {
  pending: 'Chờ xác nhận',
  confirmed: 'Đã xác nhận',
  shipping: 'Đang giao',
  delivered: 'Đã giao',
  completed: 'Hoàn thành',
  cancelled: 'Đã hủy',
  failed: 'Giao thất bại',
};

// Tên tiếng Việt của trạng thái đơn (theo giá trị lưu trong database)
const DB_ORDER_STATUS_VI = {
  'Pending confirmation': 'Chờ xác nhận',
  Confirmed: 'Đã xác nhận',
  'In Transit': 'Đang giao',
  Delivered: 'Đã giao',
  Completed: 'Hoàn thành',
  Canceled: 'Đã hủy',
  Failed: 'Giao thất bại',
};
const DB_STATUS_PATTERN = new RegExp(Object.keys(DB_ORDER_STATUS_VI).join('|'), 'g');

// Trigger báo "Không thể chuyển đơn 5 từ In Transit sang Canceled"
// → "Không thể chuyển đơn 5 từ "Đang giao" sang "Đã hủy""
function translateStatuses(message) {
  return message
    .replace(DB_STATUS_PATTERN, (status) => `"${DB_ORDER_STATUS_VI[status]}"`)
    .replace(/Thanh toán đã success/, 'Thanh toán đã thành công')
    .replace(/Thanh toán đã failed/, 'Thanh toán đã thất bại');
}

// Đổi lỗi PostgreSQL thành AppError. Trả về null nếu không phải lỗi đã biết.
function fromPgError(err) {
  const known = CONSTRAINT_MESSAGES[err.constraint];
  switch (err.code) {
    case 'P0001': // RAISE EXCEPTION trong trigger / function của database
      return new AppError(400, 'BUSINESS_RULE', translateStatuses(err.message));
    case '23001': // restrict_violation (ON DELETE RESTRICT)
      return new AppError(409, 'IN_USE', 'Dữ liệu đang được sử dụng nên không thể xóa');
    case '23505': // unique_violation
      return new AppError(409, 'DUPLICATE', known || 'Dữ liệu bị trùng');
    case '23514': // check_violation
      return new AppError(400, 'INVALID_DATA', known || `Dữ liệu không hợp lệ (${err.constraint})`);
    case '23503': // foreign_key_violation
      if (err.message.includes('update or delete')) {
        return new AppError(409, 'IN_USE', 'Dữ liệu đang được sử dụng nên không thể xóa');
      }
      return new AppError(400, 'INVALID_REFERENCE', 'Dữ liệu tham chiếu không tồn tại');
    case '23502': // not_null_violation
      return new AppError(400, 'MISSING_FIELD', `Thiếu trường bắt buộc: ${err.column}`);
    case '22P02': // invalid_text_representation (vd: enum sai)
    case '22003': // numeric_value_out_of_range
    case '22001': // string_data_right_truncation
    case '22007': // invalid_datetime_format
    case '22008':
      return new AppError(400, 'INVALID_DATA', 'Dữ liệu không hợp lệ');
    default:
      return null;
  }
}

// Middleware xử lý lỗi cuối cùng của Express
function errorHandler(err, req, res, next) {
  let appError = err instanceof AppError ? err : fromPgError(err);
  if (!appError && err.type === 'entity.parse.failed') {
    appError = badRequest('Body JSON không hợp lệ');
  }
  if (!appError) {
    console.error(err);
    appError = new AppError(500, 'INTERNAL_ERROR', 'Lỗi máy chủ, vui lòng thử lại sau');
  }
  res.status(appError.status).json({
    error: { code: appError.code, message: appError.message },
  });
}

module.exports = { ORDER_STATUS_VI, DB_ORDER_STATUS_VI, translateStatuses, AppError, badRequest, unauthorized, forbidden, notFound, conflict, fromPgError, errorHandler };
