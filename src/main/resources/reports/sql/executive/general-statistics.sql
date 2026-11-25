WITH f(from_date,to_date,category_id,subcategory_id,user_id,row_limit) AS (VALUES(?,?,?,?,?,?)),
sales AS (
    SELECT COUNT(DISTINCT s.id) AS sale_count,COALESCE(SUM(l.total),0) AS gross
    FROM f CROSS JOIN sale s JOIN sale_line l ON l.sale_id=s.id JOIN product p ON p.id=l.product_id
    WHERE s.status='COMPLETED' AND (f.from_date IS NULL OR date(s.sold_at)>=f.from_date) AND (f.to_date IS NULL OR date(s.sold_at)<=f.to_date)
      AND (f.user_id IS NULL OR s.cashier_user_id=f.user_id) AND (f.category_id IS NULL OR p.category_id=f.category_id)
      AND (f.subcategory_id IS NULL OR p.subcategory_id=f.subcategory_id)
), refunds AS (
    SELECT COUNT(DISTINCT r.id) AS return_count,COALESCE(SUM(rl.refund_amount),0) AS amount
    FROM f CROSS JOIN sale_return r JOIN sale_return_line rl ON rl.return_id=r.id JOIN sale_line sl ON sl.id=rl.sale_line_id JOIN product p ON p.id=sl.product_id
    WHERE (f.from_date IS NULL OR date(r.returned_at)>=f.from_date) AND (f.to_date IS NULL OR date(r.returned_at)<=f.to_date)
      AND (f.user_id IS NULL OR r.user_id=f.user_id) AND (f.category_id IS NULL OR p.category_id=f.category_id)
      AND (f.subcategory_id IS NULL OR p.subcategory_id=f.subcategory_id)
)
SELECT 'Productos activos' AS item,'Catálogo actual' AS detail,COUNT(*) AS quantity,COALESCE(SUM(p.stock*p.sale_price),0) AS amount
FROM f CROSS JOIN product p WHERE p.active=1 AND (f.category_id IS NULL OR p.category_id=f.category_id) AND (f.subcategory_id IS NULL OR p.subcategory_id=f.subcategory_id)
UNION ALL SELECT 'Productos con bajo stock','Existencia menor o igual al mínimo',COUNT(*),NULL
FROM f CROSS JOIN product p WHERE p.active=1 AND p.stock<=p.minimum_stock AND (f.category_id IS NULL OR p.category_id=f.category_id) AND (f.subcategory_id IS NULL OR p.subcategory_id=f.subcategory_id)
UNION ALL SELECT 'Ventas completadas','Dentro del periodo aplicado',sales.sale_count,sales.gross FROM sales
UNION ALL SELECT 'Devoluciones','Dentro del periodo aplicado',refunds.return_count,refunds.amount FROM refunds
UNION ALL SELECT 'Ingreso neto','Ventas brutas menos devoluciones',sales.sale_count,sales.gross-refunds.amount FROM sales CROSS JOIN refunds
