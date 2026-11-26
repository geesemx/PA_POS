# Secuencia: venta, pago y ticket

```mermaid
sequenceDiagram
    actor Usuario as Cajero
    participant POS as PosController
    participant Cart as ShoppingCart
    participant SS as SaleService
    participant SP as SaleCalculator
    participant Cash as CashPaymentProcessor
    participant Session as CurrentSession
    participant ProductDao as ProductDao
    participant SD as SaleDao
    participant SSD as SqliteSaleDao
    participant DB as SQLite
    participant Render as ReceiptRenderer
    participant Export as TicketExportService

    Cajero->>POS: buscar/escanea y agrega producto
    POS->>Cart: add(product)
    Cart-->>POS: SaleCartLine actualizado
    Cajero->>POS: finalizeSale()
    POS->>POS: collectCashPayment()
    Cajero->>POS: ingresar efectivo y confirmar
    POS->>Cart: lines()
    Cart-->>POS: líneas del carrito
    POS->>SS: checkoutCashFromSession(requests, amountReceived, idempotencyKey)
    SS->>Session: requireUser().id()
    Session-->>SS: cashierUserId
    SS->>SD: findByIdempotencyKey(key)
    SD->>SSD: findByIdempotencyKey(key)
    SSD->>DB: SELECT por clave idempotente
    DB-->>SSD: venta existente o vacío
    SSD-->>SD: Optional~SaleReceipt~
    SD-->>SS: Optional~SaleReceipt~
    alt clave ya utilizada
        SS-->>POS: SaleReceipt original
    else nuevo checkout
        loop cada línea solicitada
            SS->>ProductDao: findProduct(productId)
            ProductDao-->>SS: Product activo
            SS->>SP: price(product, request)
            SP-->>SS: PricedSaleLine
        end
        SS->>Cash: process(total, amountReceived)
        alt efectivo insuficiente o inválido
            Cash-->>SS: IllegalArgumentException
            SS-->>POS: mostrar error; permitir corregir efectivo
        else pago validado
            Cash-->>SS: PaymentResult y cambio
            SS->>SD: completeSale(SaleCommand)
            SD->>SSD: completeSale(command)
            SSD->>DB: BEGIN
            SSD->>DB: validar usuario activo, producto, precio y existencias
            SSD->>DB: INSERT sale y sale_line
            SSD->>DB: UPDATE stock e INSERT inventory_movement SALE
            SSD->>DB: INSERT sale_payment CASH y COMMIT
            DB-->>SSD: datos confirmados
            SSD-->>SD: SaleReceipt
            SD-->>SS: SaleReceipt
            SS-->>POS: SaleReceipt con folio, total y cambio
        end
    end
    opt venta completada
        POS->>Render: asText(receipt)
        Render-->>POS: texto de ticket
        POS-->>Cajero: showReceipt(receipt)
        opt exportación elegida
            Cajero->>POS: exportReceipt(...)
            POS->>Export: exportHtml(receipt, destination)
            Export->>Render: asHtml(receipt)
            Render-->>Export: HTML imprimible
            Export-->>POS: ruta del archivo HTML
            POS-->>Cajero: confirmación de guardado
        end
    end
```

Las llamadas a BD de `SqliteSaleDao.completeSale` son una transacción; si falla una escritura, el DAO hace rollback. No se dibuja autorización por rol ni pago no efectivo.
