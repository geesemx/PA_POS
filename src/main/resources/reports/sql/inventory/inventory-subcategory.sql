WITH f(from_date,to_date,category_id,subcategory_id,user_id,row_limit,product_id,payment_method) AS (VALUES(?,?,?,?,?,?,?,?))
SELECT COALESCE(sc.name,'Sin subcategoría') AS item, c.name || ' · productos activos: ' || COUNT(p.id) AS detail,
       COALESCE(SUM(p.stock),0) AS quantity, COALESCE(SUM(p.stock*p.sale_price),0) AS amount
FROM f CROSS JOIN category c LEFT JOIN subcategory sc ON sc.category_id=c.id AND sc.active=1
LEFT JOIN product p ON p.category_id=c.id AND p.subcategory_id IS sc.id AND p.active=1
  AND (f.category_id IS NULL OR p.category_id=f.category_id)
  AND (f.subcategory_id IS NULL OR p.subcategory_id=f.subcategory_id)
  AND (f.product_id IS NULL OR p.id=f.product_id)
WHERE c.active=1 AND (f.category_id IS NULL OR c.id=f.category_id)
GROUP BY c.id,c.name,sc.id,sc.name ORDER BY c.name,sc.name
