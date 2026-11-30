WITH f(from_date,to_date,category_id,subcategory_id,user_id,row_limit,product_id,payment_method) AS (VALUES(?,?,?,?,?,?,?,?)),
filtered_sales AS (
    SELECT s.id,s.sold_at,s.total
    FROM f CROSS JOIN sale s JOIN sale_payment pay ON pay.sale_id=s.id
    WHERE s.status='COMPLETED'
      AND (f.from_date IS NULL OR date(s.sold_at)>=f.from_date)
      AND (f.to_date IS NULL OR date(s.sold_at)<=f.to_date)
      AND (f.user_id IS NULL OR s.cashier_user_id=f.user_id)
      AND (f.payment_method IS NULL OR CASE f.payment_method WHEN 'CASH' THEN pay.cash_amount>0 WHEN 'CARD' THEN pay.card_amount>0 WHEN 'TRANSFER' THEN pay.transfer_amount>0 ELSE pay.payment_method=f.payment_method END)
      AND (f.product_id IS NULL OR EXISTS (SELECT 1 FROM sale_line pl WHERE pl.sale_id=s.id AND pl.product_id=f.product_id))
      AND (f.category_id IS NULL AND f.subcategory_id IS NULL OR EXISTS (
          SELECT 1 FROM sale_line fl JOIN product fp ON fp.id=fl.product_id
          WHERE fl.sale_id=s.id AND (f.category_id IS NULL OR fp.category_id=f.category_id)
            AND (f.subcategory_id IS NULL OR fp.subcategory_id=f.subcategory_id)))
)
SELECT date(fs.sold_at) AS item,
       'Operaciones: ' || COUNT(*) || ' · Promedio por venta: $' || printf('%.2f',AVG(fs.total)) ||
       ' · Unidades vendidas: ' || COALESCE((SELECT SUM(sl.quantity) FROM sale_line sl JOIN product sp ON sp.id=sl.product_id JOIN f ON 1=1
           WHERE sl.sale_id IN (SELECT id FROM filtered_sales WHERE date(sold_at)=date(fs.sold_at))
             AND (f.product_id IS NULL OR sp.id=f.product_id) AND (f.category_id IS NULL OR sp.category_id=f.category_id)
             AND (f.subcategory_id IS NULL OR sp.subcategory_id=f.subcategory_id)),0) AS detail,
       COUNT(*) AS quantity,SUM(fs.total) AS amount
FROM filtered_sales fs
GROUP BY date(fs.sold_at)
ORDER BY date(fs.sold_at)
