WITH f(from_date,to_date,category_id,subcategory_id,user_id,row_limit,product_id,payment_method) AS (VALUES(?,?,?,?,?,?,?,?))
SELECT p.name AS item,
       p.internal_code || ' · ' || c.name || ' / ' || COALESCE(sc.name,'Sin subcategoría') || ' · ' || p.unit ||
       ' · compra actual: $' || p.purchase_price || ' · venta actual: $' || p.sale_price || ' · estado: Activo' AS detail,
       p.stock AS quantity, p.stock * p.sale_price AS amount
FROM f CROSS JOIN product p JOIN category c ON c.id=p.category_id
LEFT JOIN subcategory sc ON sc.id=p.subcategory_id
WHERE p.active=1 AND (f.category_id IS NULL OR p.category_id=f.category_id)
  AND (f.subcategory_id IS NULL OR p.subcategory_id=f.subcategory_id)
  AND (f.product_id IS NULL OR p.id=f.product_id)
ORDER BY c.name,p.name
