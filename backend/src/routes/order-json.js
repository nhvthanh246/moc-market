// Đọc đơn hàng kèm chi tiết, thanh toán, vận chuyển. Dùng chung cho khách hàng, seller, admin.
// Trạng thái / phương thức thanh toán đổi từ giá trị DB sang mã API (xem src/status.js).
const db = require('../db');
const { badRequest, ORDER_STATUS_VI } = require('../errors');
const {
  orderStatusFromDb, orderStatusToDb, paymentMethodFromDb, paymentStatusFromDb, money,
} = require('../status');

// Lấy các đơn thỏa điều kiện `where` (SQL trên bảng orders, alias o).
// Ví dụ: loadOrders('o.customer_id = $1', [5])
async function loadOrders(where, params, { limit = 100, offset = 0 } = {}) {
  const orders = await db.query(
    `SELECT o.*, s.shop_name, vc.code AS voucher_code, sh.shipment_name,
            a.full_name AS customer_name, a.username AS customer_username, a.email AS customer_email
       FROM orders o
       JOIN shops s ON s.shop_id = o.shop_id
       JOIN accounts a ON a.account_id = o.customer_id
       LEFT JOIN vouchers vc ON vc.voucher_id = o.voucher_id
       LEFT JOIN shipments sh ON sh.shipment_id = o.shipment_id
      WHERE ${where}
      ORDER BY o.created_at DESC, o.order_id DESC
      LIMIT ${Number(limit)} OFFSET ${Number(offset)}`,
    params
  );
  if (orders.length === 0) return [];

  const ids = orders.map((o) => o.order_id);
  // Tên sản phẩm, nhãn biến thể, ảnh: lấy theo sản phẩm/biến thể hiện tại (đơn chỉ chụp giá và hoa hồng)
  const items = await db.query(
    `SELECT oi.*, v.product_id, v.type, v.image_url, p.product_name
       FROM order_items oi
       JOIN variants v ON v.variant_id = oi.variant_id
       JOIN products p ON p.product_id = v.product_id
      WHERE oi.order_id = ANY($1::int[]) ORDER BY p.product_name, oi.variant_id`,
    [ids]
  );
  const payments = await db.query(
    'SELECT * FROM payments WHERE order_id = ANY($1::int[]) ORDER BY payment_id', [ids]
  );

  return orders.map((o) => {
    const orderItems = items.filter((i) => i.order_id === o.order_id);
    return {
      id: o.order_id,
      customerId: o.customer_id,
      customerName: o.customer_name || o.customer_username,
      customerEmail: o.customer_email,
      shopId: o.shop_id,
      shopName: o.shop_name,
      status: orderStatusFromDb(o.order_status),
      shippingAddress: o.shipping_address,
      // Tiền hàng (trước giảm giá, không gồm phí ship)
      subtotal: orderItems.reduce((sum, i) => sum + money(i.unit_price) * i.quantity, 0),
      shippingFee: money(o.shipping_fee),
      discountAmount: money(o.discount_amount),
      totalAmount: money(o.total_amount),
      voucherCode: o.voucher_code,
      createdAt: o.created_at,
      items: orderItems.map((i) => ({
        variantId: i.variant_id,
        productId: i.product_id,
        productName: i.product_name,
        variantLabel: i.type,
        imageUrl: i.image_url,
        unitPrice: money(i.unit_price),
        quantity: i.quantity,
        lineTotal: money(i.unit_price) * i.quantity,
        commissionRate: Number(i.commission_rate),
        rating: i.rating,
      })),
      payments: payments.filter((p) => p.order_id === o.order_id).map((p) => ({
        id: p.payment_id,
        method: paymentMethodFromDb(p.method),
        status: paymentStatusFromDb(p.status),
        amount: money(p.amount),
        createdAt: p.created_at,
      })),
      shipment: o.shipment_id
        ? { carrierId: o.shipment_id, carrierName: o.shipment_name, trackingCode: o.tracking_code }
        : null,
    };
  });
}

async function loadOrder(orderId) {
  const [order] = await loadOrders('o.order_id = $1', [orderId]);
  return order || null;
}

// Thêm điều kiện lọc ?status= (mã API) vào câu WHERE. Trả về chuỗi điều kiện.
function statusFilter(query, params) {
  if (!query.status) return null;
  params.push(orderStatusToDb(String(query.status)));
  return `o.order_status = $${params.length}`;
}

// Trigger cho phép UPDATE sang đúng trạng thái hiện tại (không làm gì).
// Với API, thao tác lặp lại (vd hủy đơn đã hủy) nên báo lỗi rõ ràng.
// currentDbStatus: giá trị DB; newApiStatus: mã API.
function assertStatusChange(currentDbStatus, newApiStatus) {
  if (orderStatusFromDb(currentDbStatus) === newApiStatus) {
    throw badRequest(`Đơn hàng đã ở trạng thái "${ORDER_STATUS_VI[newApiStatus]}"`);
  }
}

// Đổi trạng thái đơn (mã API). Đơn bị hủy / giao thất bại: khoản thanh toán còn chờ
// (chưa thu tiền) được đánh dấu thất bại. Tồn kho và lượt voucher do trigger 9 tự hoàn.
async function changeStatus(orderId, newApiStatus) {
  const dbStatus = orderStatusToDb(newApiStatus);
  await db.withTransaction(async (client) => {
    await client.query('UPDATE orders SET order_status = $2 WHERE order_id = $1', [orderId, dbStatus]);
    if (dbStatus === 'Canceled' || dbStatus === 'Failed') {
      await client.query("UPDATE payments SET status = 'failed' WHERE order_id = $1 AND status = 'pending'", [orderId]);
    }
  });
}

module.exports = { loadOrders, loadOrder, statusFilter, assertStatusChange, changeStatus };
