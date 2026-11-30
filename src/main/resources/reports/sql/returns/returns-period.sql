WITH f(from_date,to_date,category_id,subcategory_id,user_id,row_limit,product_id,payment_method) AS (VALUES(?,?,?,?,?,?,?,?))
SELECT date(r.returned_at) AS item,
       u.display_name || ' · devoluciones: ' || COUNT(r.id) AS detail,
       COALESCE(SUM((SELECT SUM(rl.quantity) FROM sale_return_line rl WHERE rl.return_id=r.id)),0) AS quantity,
       SUM(r.total_refund) AS amount
FROM f CROSS JOIN sale_return r JOIN app_user u ON u.id=r.user_id
JOIN sale s ON s.id=r.sale_id JOIN sale_payment pay ON pay.sale_id=s.id
WHERE (f.from_date IS NULL OR date(r.returned_at)>=f.from_date)
  AND (f.to_date IS NULL OR date(r.returned_at)<=f.to_date)
  AND (f.user_id IS NULL OR r.user_id=f.user_id)
  AND (f.payment_method IS NULL OR CASE f.payment_method WHEN 'CASH' THEN pay.cash_amount>0 WHEN 'CARD' THEN pay.card_amount>0 WHEN 'TRANSFER' THEN pay.transfer_amount>0 ELSE pay.payment_method=f.payment_method END)
  AND (f.category_id IS NULL AND f.subcategory_id IS NULL OR EXISTS (
      SELECT 1 FROM sale_return_line rl JOIN sale_line sl ON sl.id=rl.sale_line_id JOIN product p ON p.id=sl.product_id
      WHERE rl.return_id=r.id AND (f.category_id IS NULL OR p.category_id=f.category_id)
        AND (f.subcategory_id IS NULL OR p.subcategory_id=f.subcategory_id)))
  AND (f.product_id IS NULL OR EXISTS (SELECT 1 FROM sale_return_line prl JOIN sale_line psl ON psl.id=prl.sale_line_id WHERE prl.return_id=r.id AND psl.product_id=f.product_id))
GROUP BY date(r.returned_at),u.id,u.display_name ORDER BY date(r.returned_at),u.display_name
