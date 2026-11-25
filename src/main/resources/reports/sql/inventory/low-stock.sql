WITH f(from_date,to_date,category_id,subcategory_id,user_id,row_limit) AS (VALUES(?,?,?,?,?,?))
SELECT p.name AS item, p.internal_code || ' · existencia: ' || p.stock || ' ' || p.unit || ' · mínimo: ' || p.minimum_stock AS detail,
       p.stock AS quantity, p.stock*p.sale_price AS amount
FROM f CROSS JOIN product p
WHERE p.active=1 AND p.stock<=p.minimum_stock
  AND (f.category_id IS NULL OR p.category_id=f.category_id)
  AND (f.subcategory_id IS NULL OR p.subcategory_id=f.subcategory_id)
ORDER BY (p.minimum_stock-p.stock) DESC,p.name
