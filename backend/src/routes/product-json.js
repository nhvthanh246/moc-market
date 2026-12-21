// Câu SQL và hàm chuyển đổi dùng chung cho sản phẩm (khách hàng và seller).
const db = require('../db');

// Phần FROM: sản phẩm + shop + danh mục + giá thấp/cao nhất + điểm đánh giá
const PRODUCT_SELECT = `
  FROM products p
  JOIN shops s ON s.shop_id = p.shop_id
  JOIN categories c ON c.category_id = p.category_id
  JOIN product_rating_stats r ON r.product_id = p.product_id
  LEFT JOIN LATERAL (
    SELECT min(price) AS min_price, max(price) AS max_price, sum(stock_quantity) AS total_stock
      FROM product_variants WHERE product_id = p.product_id AND is_active
  ) v ON true`;

function productJson(r) {
  return {
    id: r.product_id,
    shopId: r.shop_id,
    shopName: r.shop_name,
    categoryId: r.category_id,
    categoryName: r.category_name,
    name: r.name,
    description: r.description,
    imageUrl: r.image_url,
    status: r.status,
    minPrice: r.min_price,
    maxPrice: r.max_price,
    totalStock: r.total_stock,
    avgRating: r.avg_rating,
    ratingCount: r.rating_count,
    createdAt: r.created_at,
  };
}

// Nhãn hiển thị của biến thể, giống cách hàm checkout tạo variant_label
function variantLabel(v) {
  return [v.color, v.size].filter(Boolean).join(' / ') || 'Mặc định';
}

function variantJson(v) {
  return {
    id: v.variant_id,
    productId: v.product_id,
    sku: v.sku,
    color: v.color,
    size: v.size,
    label: variantLabel(v),
    price: v.price,
    stockQuantity: v.stock_quantity,
    isActive: v.is_active,
  };
}

// Gắn danh sách biến thể vào từng sản phẩm bằng MỘT câu SQL (tránh gọi N lần).
// activeOnly = true: khách hàng chỉ thấy biến thể đang bán.
async function withVariants(products, { activeOnly }) {
  if (products.length === 0) return products;
  const ids = products.map((p) => p.id);
  const rows = await db.query(
    `SELECT * FROM product_variants
      WHERE product_id = ANY($1::bigint[]) ${activeOnly ? 'AND is_active' : ''}
      ORDER BY variant_id`,
    [ids]
  );
  return products.map((p) => ({
    ...p,
    variants: rows.filter((v) => v.product_id === p.id).map(variantJson),
  }));
}

module.exports = { PRODUCT_SELECT, productJson, variantJson, variantLabel, withVariants };
