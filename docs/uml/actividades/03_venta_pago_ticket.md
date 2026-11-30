# Actividades: venta, pago y ticket

```mermaid
flowchart TD
    A([Inicio]) --> B[PosController busca o escanea productos]
    B --> C[ShoppingCart agrega o incrementa línea]
    C --> D[Editar cantidades o descuento]
    D --> E[Calcular subtotal descuento y total]
    E --> F[PosController.finalizeSale]
    F --> G{Carrito no vacío y sesión iniciada}
    G -- No --> H[Mostrar validación]
    H --> Z([Fin sin venta])
    G -- Sí --> I[collectCashPayment solicita efectivo]
    I --> J[Crear SaleLineRequest por línea]
    J --> K[SaleService.checkoutCashFromSession]
    K --> L[SaleCalculator.price por producto]
    L --> M[CashPaymentProcessor.process]
    M --> N{Efectivo suficiente y datos válidos}
    N -- No --> O[Mostrar error de cobro]
    O --> I
    N -- Sí --> P[SaleDao.completeSale]
    P --> Q[SqliteSaleDao transacción: validar usuario, precio y existencia]
    Q --> R{Validación y todas las escrituras correctas}
    R -- No --> S[Rollback de venta, líneas, pago, stock y movimientos]
    S --> O
    R -- Sí --> T[Insertar venta, líneas, pago CASH, descuento de stock y movimientos SALE]
    T --> U[Commit y devolver SaleReceipt con folio/cambio]
    U --> V[PosController.completeUiAfterSale]
    V --> W[ReceiptRenderer.asText para vista previa]
    W --> X{¿Exportar HTML?}
    X -- No --> Z2([Fin])
    X -- Sí --> Y[TicketExportService.exportHtml]
    Y --> Z2
```

El cobro admite efectivo, tarjeta y mixto; los importes aplicados deben cubrir el total y solo el efectivo neto altera caja. La impresión física depende del escritorio; se ofrece vista previa y exportación HTML. La misma clave idempotente permite recuperar la venta previa en un reintento.
