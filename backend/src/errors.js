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

// Thông báo dễ hiểu cho các ràng buộc UNIQUE / CHECK trong schema.sql
const CONSTRAINT_MESSAGES = {
  accounts_username_uq: 'Tên đăng nhập đã được sử dụng',
  accounts_email_uq: 'Email đã được sử dụng',
  accounts_phone_uq: 'Số điện thoại đã được sử dụng',
  accounts_email_format: 'Email không hợp lệ',
  accounts_phone_format: 'Số điện thoại không hợp lệ (9–15 chữ số)',
  shops_owner_id_key: 'Mỗi tài khoản chỉ được mở một gian hàng',
  shops_name_key: 'Tên gian hàng đã tồn tại',
  categories_name_uq: 'Tên danh mục đã tồn tại trong cùng danh mục cha',
  categories_not_own_parent: 'Danh mục không thể là cha của chính nó',
  product_variants_sku_key: 'Mã SKU đã tồn tại',
  product_variants_option_uq: 'Sản phẩm đã có biến thể với màu/size này',
  product_variants_price_check: 'Giá phải lớn hơn 0',
  product_variants_stock_quantity_check: 'Tồn kho không được âm',
  vouchers_code_uq: 'Mã voucher đã tồn tại',
  vouchers_period_valid: 'Ngày kết thúc phải sau ngày bắt đầu',
  vouchers_usage_valid: 'Số lượt đã dùng vượt quá giới hạn',
  vouchers_percent_valid: 'Giảm theo phần trăm không được vượt quá 100',
  shipping_carriers_name_key: 'Tên đơn vị vận chuyển đã tồn tại',
  shipments_tracking_code_key: 'Mã vận đơn đã tồn tại',
  shipments_order_id_key: 'Đơn hàng đã có vận đơn',
  order_items_rating_check: 'Số sao phải từ 1 đến 5',
  reviews_comment_check: 'Nội dung bình luận không được để trống',
  payments_one_success_uq: 'Đơn hàng đã được thanh toán',
};

// Tên tiếng Việt của trạng thái đơn
const ORDER_STATUS_VI = {
  pending: 'Chờ xác nhận',
  confirmed: 'Đã xác nhận',
  shipping: 'Đang giao',
  delivered: 'Đã giao',
  completed: 'Hoàn thành',
  cancelled: 'Đã hủy',
};

// Trigger báo "Không thể chuyển đơn 5 từ shipping sang cancelled" → đổi tên trạng thái sang tiếng Việt
function translateStatuses(message) {
  return message.replace(/từ (\w+) sang (\w+)$/, (all, from, to) =>
    `từ "${ORDER_STATUS_VI[from] || from}" sang "${ORDER_STATUS_VI[to] || to}"`);
}

// Đổi lỗi PostgreSQL thành AppError. Trả về null nếu không phải lỗi đã biết.
function fromPgError(err) {
  const known = CONSTRAINT_MESSAGES[err.constraint];
  switch (err.code) {
    case 'P0001': // RAISE EXCEPTION trong trigger / hàm checkout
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

module.exports = { ORDER_STATUS_VI, AppError, badRequest, unauthorized, forbidden, notFound, conflict, fromPgError, errorHandler };
