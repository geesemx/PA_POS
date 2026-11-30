WITH f(from_date,to_date,category_id,subcategory_id,user_id,row_limit,product_id,payment_method) AS (VALUES(?,?,?,?,?,?,?,?)),
sales AS (
    SELECT COUNT(DISTINCT s.id) AS sale_count, COALESCE(SUM(l.total),0) AS gross
    FROM f CROSS JOIN sale s JOIN app_user u ON u.id=s.cashier_user_id JOIN sale_payment pay ON pay.sale_id=s.id
    JOIN sale_line l ON l.sale_id=s.id JOIN product p ON p.id=l.product_id
    WHERE s.status='COMPLETED' AND (f.from_date IS NULL OR date(s.sold_at)>=f.from_date)
      AND (f.to_date IS NULL OR date(s.sold_at)<=f.to_date) AND (f.user_id IS NULL OR s.cashier_user_id=f.user_id)
      AND (f.category_id IS NULL OR p.category_id=f.category_id) AND (f.subcategory_id IS NULL OR p.subcategory_id=f.subcategory_id)
      AND (f.product_id IS NULL OR p.id=f.product_id) AND (f.payment_method IS NULL OR CASE f.payment_method WHEN 'CASH' THEN pay.cash_amount>0 WHEN 'CARD' THEN pay.card_amount>0 WHEN 'TRANSFER' THEN pay.transfer_amount>0 ELSE pay.payment_method=f.payment_method END)
), refunds AS (
    SELECT COALESCE(SUM(rl.refund_amount),0) AS amount
    FROM f CROSS JOIN sale_return r JOIN app_user u ON u.id=r.user_id JOIN sale s ON s.id=r.sale_id JOIN sale_payment pay ON pay.sale_id=s.id
    JOIN sale_return_line rl ON rl.return_id=r.id JOIN sale_line sl ON sl.id=rl.sale_line_id JOIN product p ON p.id=sl.product_id
    WHERE (f.from_date IS NULL OR date(r.returned_at)>=f.from_date) AND (f.to_date IS NULL OR date(r.returned_at)<=f.to_date)
      AND (f.user_id IS NULL OR r.user_id=f.user_id) AND (f.category_id IS NULL OR p.category_id=f.category_id)
      AND (f.subcategory_id IS NULL OR p.subcategory_id=f.subcategory_id)
      AND (f.product_id IS NULL OR p.id=f.product_id) AND (f.payment_method IS NULL OR CASE f.payment_method WHEN 'CASH' THEN pay.cash_amount>0 WHEN 'CARD' THEN pay.card_amount>0 WHEN 'TRANSFER' THEN pay.transfer_amount>0 ELSE pay.payment_method=f.payment_method END)
)
SELECT 'Ingresos netos' AS item,
       'Ventas: ' || sales.sale_count || ' · ventas brutas: ' || printf('%.2f',sales.gross) || ' · devoluciones: ' || printf('%.2f',refunds.amount) AS detail,
       sales.sale_count AS quantity, sales.gross-refunds.amount AS amount
FROM sales CROSS JOIN refunds
