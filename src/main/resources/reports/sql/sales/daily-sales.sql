WITH f(from_date,to_date,category_id,subcategory_id,user_id,row_limit) AS (VALUES(?,?,?,?,?,?))
SELECT date(s.sold_at) AS item,
       u.display_name || ' · ventas: ' || COUNT(s.id) AS detail,
       COUNT(s.id) AS quantity, SUM(s.total) AS amount
FROM f CROSS JOIN sale s JOIN app_user u ON u.id=s.cashier_user_id
WHERE s.status='COMPLETED'
  AND (f.from_date IS NULL OR date(s.sold_at)>=f.from_date)
  AND (f.to_date IS NULL OR date(s.sold_at)<=f.to_date)
  AND (f.user_id IS NULL OR s.cashier_user_id=f.user_id)
  AND (f.category_id IS NULL AND f.subcategory_id IS NULL OR EXISTS (
      SELECT 1 FROM sale_line fl JOIN product fp ON fp.id=fl.product_id
      WHERE fl.sale_id=s.id AND (f.category_id IS NULL OR fp.category_id=f.category_id)
        AND (f.subcategory_id IS NULL OR fp.subcategory_id=f.subcategory_id)))
GROUP BY date(s.sold_at),u.id,u.display_name ORDER BY date(s.sold_at),u.display_name
