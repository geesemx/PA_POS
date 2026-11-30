WITH f(from_date,to_date,category_id,subcategory_id,user_id,row_limit,product_id,payment_method) AS (VALUES(?,?,?,?,?,?,?,?))
SELECT s.folio AS item,
       s.sold_at || ' · ' || u.display_name || ' · ' || p.payment_method AS detail,
       (SELECT COUNT(*) FROM sale_line l WHERE l.sale_id=s.id) AS quantity, s.total AS amount
FROM f CROSS JOIN sale s JOIN app_user u ON u.id=s.cashier_user_id
JOIN sale_payment p ON p.sale_id=s.id
WHERE s.status='COMPLETED'
  AND (f.from_date IS NULL OR date(s.sold_at)>=f.from_date)
  AND (f.to_date IS NULL OR date(s.sold_at)<=f.to_date)
  AND (f.user_id IS NULL OR s.cashier_user_id=f.user_id)
  AND (f.payment_method IS NULL OR CASE f.payment_method WHEN 'CASH' THEN p.cash_amount>0 WHEN 'CARD' THEN p.card_amount>0 WHEN 'TRANSFER' THEN p.transfer_amount>0 ELSE p.payment_method=f.payment_method END)
  AND (f.product_id IS NULL OR EXISTS (SELECT 1 FROM sale_line pl WHERE pl.sale_id=s.id AND pl.product_id=f.product_id))
  AND (f.category_id IS NULL AND f.subcategory_id IS NULL OR EXISTS (
      SELECT 1 FROM sale_line fl JOIN product fp ON fp.id=fl.product_id
      WHERE fl.sale_id=s.id AND (f.category_id IS NULL OR fp.category_id=f.category_id)
        AND (f.subcategory_id IS NULL OR fp.subcategory_id=f.subcategory_id)))
ORDER BY s.sold_at DESC,s.id DESC
