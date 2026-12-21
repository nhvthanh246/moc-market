// Đọc đơn hàng kèm chi tiết, thanh toán, vận đơn. Dùng chung cho khách hàng và seller.
const db = require('../db');
const { badRequest, ORDER_STATUS_VI } = require('../errors');

// Lấy các đơn thỏa điều kiện `where` (SQL trên bảng orders, alias o).
// Ví dụ: loadOrders('o.customer_id = $1', [5])
async function loadOrders(where, params, { limit = 100, offset = 0 } = {}) {
  const orders = await db.query(
    `SELECT o.*, s.name AS shop_name, v.code AS voucher_code,
            a.full_name AS customer_name, a.username AS customer_username,
            a.email AS customer_email
       FROM orders o
       JOIN shops s ON s.shop_id = o.shop_id
       JOIN accounts a ON a.account_id = o.customer_id
       LEFT JOIN vouchers v ON v.voucher_id = o.voucher_id
      WHERE ${where}
      ORDER BY o.created_at DESC, o.order_id DESC
      LIMIT ${Number(limit)} OFFSET ${Number(offset)}`,
    params
  );
  if (orders.length === 0) return [];

  const ids = orders.map((o) => o.order_id);
  const items = await db.query(
    `SELECT oi.*, pv.product_id, p.image_url
       FROM order_items oi
       JOIN product_variants pv USING (variant_id)
       JOIN products p USING (product_id)
      WHERE oi.order_id = ANY($1) ORDER BY oi.product_name`,
    [ids]
  );
  const payments = await db.query(
    'SELECT * FROM payments WHERE order_id = ANY($1) ORDER BY payment_id', [ids]
  );
  const shipments = await db.query(
    `SELECT sh.*, c.name AS carrier_name FROM shipments sh
       JOIN shipping_carriers c USING (carrier_id) WHERE sh.order_id = ANY($1)`,
    [ids]
  );

  return orders.map((o) => {
    const shipment = shipments.find((s) => s.order_id === o.order_id);
    return {
      id: o.order_id,
      customerId: o.customer_id,
      customerName: o.customer_name || o.customer_username,
      customerEmail: o.customer_email,
      shopId: o.shop_id,
      shopName: o.shop_name,
      status: o.status,
      recipientName: o.recipient_name,
      recipientPhone: o.recipient_phone,
      shippingAddress: o.shipping_address,
      subtotal: o.subtotal,
      shippingFee: o.shipping_fee,
      discountAmount: o.discount_amount,
      totalAmount: o.total_amount,
      voucherCode: o.voucher_code,
      cancelReason: o.cancel_reason,
      createdAt: o.created_at,
      updatedAt: o.updated_at,
      cancelledAt: o.cancelled_at,
      completedAt: o.completed_at,
      items: items.filter((i) => i.order_id === o.order_id).map((i) => ({
        variantId: i.variant_id,
        productId: i.product_id,
        productName: i.product_name,
        variantLabel: i.variant_label,
        imageUrl: i.image_url,
        unitPrice: i.unit_price,
        quantity: i.quantity,
        lineTotal: i.line_total,
        rating: i.rating,
        ratedAt: i.rated_at,
      })),
      payments: payments.filter((p) => p.order_id === o.order_id).map((p) => ({
        id: p.payment_id,
        method: p.method,
        status: p.status,
        amount: p.amount,
        transactionRef: p.transaction_ref,
        createdAt: p.created_at,
        paidAt: p.paid_at,
      })),
      shipment: shipment
        ? {
            carrierId: shipment.carrier_id,
            carrierName: shipment.carrier_name,
            trackingCode: shipment.tracking_code,
            createdAt: shipment.created_at,
            deliveredAt: shipment.delivered_at,
          }
        : null,
    };
  });
}

async function loadOrder(orderId) {
  const [order] = await loadOrders('o.order_id = $1', [orderId]);
  return order || null;
}

// Trigger trong schema cho phép UPDATE sang đúng trạng thái hiện tại (không làm gì).
// Với API, thao tác lặp lại (vd hủy đơn đã hủy) nên báo lỗi rõ ràng.
function assertStatusChange(currentStatus, newStatus) {
  if (currentStatus === newStatus) {
    throw badRequest(`Đơn hàng đã ở trạng thái "${ORDER_STATUS_VI[newStatus]}"`);
  }
}

module.exports = { loadOrders, loadOrder, assertStatusChange };
