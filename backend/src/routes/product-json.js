// Câu SQL và hàm chuyển đổi dùng chung cho sản phẩm (khách hàng và seller).
const db = require('../db');
const { money } = require('../status');

// Khách hàng: đọc từ view v_product_listing / hàm fn_search_products (chỉ sản phẩm active của shop active).
// Người bán: cần cả sản phẩm ẩn/ngừng bán nên tự tính giống view, trên mọi sản phẩm.
// Cột trả về giống v_product_listing, thêm status.
const SELLER_PRODUCT_SELECT = `
  SELECT p.product_id, p.product_name, p.description, p.status, p.created_at,
         s.shop_id, s.shop_name, c.category_id, c.category_name,
         vs.min_price, vs.max_price, vs.total_stock, vs.image_url,
         rs.avg_rating, COALESCE(rs.rating_count, 0) AS rating_count, COALESCE(ss.sold_count, 0) AS sold_count
    FROM products p
    JOIN shops s ON s.shop_id = p.shop_id
    JOIN categories c ON c.category_id = p.category_id
    LEFT JOIN LATERAL (
      SELECT MIN(v.unit_price) AS min_price, MAX(v.unit_price) AS max_price,
             SUM(v.stock_quantity) AS total_stock, MIN(v.image_url) AS image_url
        FROM variants v WHERE v.product_id = p.product_id
    ) vs ON TRUE
    LEFT JOIN LATERAL (
      SELECT ROUND(AVG(oi.rating), 2) AS avg_rating, COUNT(oi.rating) AS rating_count
        FROM variants v JOIN order_items oi ON oi.variant_id = v.variant_id
       WHERE v.product_id = p.product_id AND oi.rating IS NOT NULL
    ) rs ON TRUE
    LEFT JOIN LATERAL (
      SELECT SUM(oi.quantity) AS sold_count
        FROM variants v
        JOIN order_items oi ON oi.variant_id = v.variant_id
        JOIN orders o ON o.order_id = oi.order_id
       WHERE v.product_id = p.product_id AND o.order_status = 'Completed'
    ) ss ON TRUE`;

function productJson(r) {
  return {
    id: r.product_id,
    shopId: r.shop_id,
    shopName: r.shop_name,
    categoryId: r.category_id,
    categoryName: r.category_name,
    name: r.product_name,
    description: r.description,
    imageUrl: r.image_url,          // ảnh đại diện = MIN(image_url) của các biến thể
    status: r.status || 'active',   // v_product_listing chỉ có sản phẩm active
    minPrice: money(r.min_price),
    maxPrice: money(r.max_price),
    totalStock: r.total_stock === null || r.total_stock === undefined ? 0 : Number(r.total_stock),
    avgRating: r.avg_rating === null || r.avg_rating === undefined ? null : Number(r.avg_rating),
    ratingCount: Number(r.rating_count || 0),
    soldCount: Number(r.sold_count || 0),
    createdAt: r.created_at,
  };
}

function variantJson(v) {
  return {
    id: v.variant_id,
    productId: v.product_id,
    sku: v.sku,
    label: v.type,        // nhãn hiển thị = variants.type (vd "Tiêu chuẩn", "Cao cấp")
    color: v.color,
    size: v.size,
    price: money(v.unit_price),
    stockQuantity: v.stock_quantity,
    imageUrl: v.image_url,
  };
}

// Gắn danh sách biến thể vào từng sản phẩm bằng MỘT câu SQL (tránh gọi N lần).
async function withVariants(products) {
  if (products.length === 0) return products;
  const ids = products.map((p) => p.id);
  const rows = await db.query(
    'SELECT * FROM variants WHERE product_id = ANY($1::int[]) ORDER BY variant_id',
    [ids]
  );
  return products.map((p) => ({
    ...p,
    variants: rows.filter((v) => v.product_id === p.id).map(variantJson),
  }));
}

module.exports = { SELLER_PRODUCT_SELECT, productJson, variantJson, withVariants };
