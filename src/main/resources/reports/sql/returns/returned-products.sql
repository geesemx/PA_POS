WITH f(from_date,to_date,category_id,subcategory_id,user_id,row_limit,product_id,payment_method) AS (VALUES(?,?,?,?,?,?,?,?))
SELECT sl.product_name AS item,
       sl.product_code || ' · ' || rl.disposition || ' · devoluciones: ' || COUNT(DISTINCT r.id) AS detail,
       SUM(rl.quantity) AS quantity, SUM(rl.refund_amount) AS amount
FROM f CROSS JOIN sale_return r JOIN app_user u ON u.id=r.user_id
JOIN sale s ON s.id=r.sale_id JOIN sale_payment pay ON pay.sale_id=s.id
JOIN sale_return_line rl ON rl.return_id=r.id JOIN sale_line sl ON sl.id=rl.sale_line_id
JOIN product p ON p.id=sl.product_id
WHERE (f.from_date IS NULL OR date(r.returned_at)>=f.from_date)
  AND (f.to_date IS NULL OR date(r.returned_at)<=f.to_date)
  AND (f.category_id IS NULL OR p.category_id=f.category_id)
  AND (f.subcategory_id IS NULL OR p.subcategory_id=f.subcategory_id)
  AND (f.user_id IS NULL OR r.user_id=f.user_id)
  AND (f.payment_method IS NULL OR CASE f.payment_method WHEN 'CASH' THEN pay.cash_amount>0 WHEN 'CARD' THEN pay.card_amount>0 WHEN 'TRANSFER' THEN pay.transfer_amount>0 ELSE pay.payment_method=f.payment_method END)
  AND (f.product_id IS NULL OR p.id=f.product_id)
GROUP BY sl.product_id,sl.product_code,sl.product_name,rl.disposition ORDER BY quantity DESC,sl.product_name
