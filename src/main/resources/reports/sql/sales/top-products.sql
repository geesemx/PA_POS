WITH f(from_date,to_date,category_id,subcategory_id,user_id,row_limit) AS (VALUES(?,?,?,?,?,?))
SELECT l.product_name AS item, l.product_code || ' · ' || c.name AS detail,
       SUM(l.quantity) AS quantity, SUM(l.total) AS amount
FROM f CROSS JOIN sale s JOIN app_user u ON u.id=s.cashier_user_id
JOIN sale_line l ON l.sale_id=s.id JOIN product p ON p.id=l.product_id
JOIN category c ON c.id=p.category_id
WHERE s.status='COMPLETED'
  AND (f.from_date IS NULL OR date(s.sold_at)>=f.from_date)
  AND (f.to_date IS NULL OR date(s.sold_at)<=f.to_date)
  AND (f.category_id IS NULL OR p.category_id=f.category_id)
  AND (f.subcategory_id IS NULL OR p.subcategory_id=f.subcategory_id)
  AND (f.user_id IS NULL OR s.cashier_user_id=f.user_id)
GROUP BY l.product_id,l.product_code,l.product_name,c.name
ORDER BY quantity DESC,amount DESC,l.product_name LIMIT (SELECT COALESCE(row_limit,20) FROM f)
