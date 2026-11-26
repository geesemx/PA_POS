# Secuencia: devolución

```mermaid
sequenceDiagram
    actor Usuario
    participant HC as SalesHistoryController
    participant HS as SalesHistoryService
    participant SaleDao as SaleDao
    participant RS as ReturnService
    participant CS as CurrentSession
    participant RD as ReturnDao
    participant SRD as SqliteReturnDao
    participant DB as SQLite

    Usuario->>HC: seleccionar venta y abrir devolución
    HC->>RS: returnableLines(saleId)
    RS->>RD: findReturnableLines(saleId)
    RD->>SRD: findReturnableLines(saleId)
    SRD->>DB: consultar líneas y saldo no devuelto
    DB-->>SRD: líneas y cantidades retornables
    SRD-->>RD: ReturnedSaleLine
    RD-->>RS: líneas retornables
    RS-->>HC: mostrar líneas elegibles
    Usuario->>HC: elegir cantidades, motivo y RESTOCK/DISCARD
    HC->>RS: process(saleId, reason, lines)
    RS->>CS: requireUser()
    CS-->>RS: User
    RS->>RS: validar sesión, motivo y líneas únicas
    RS->>RD: completeReturn(ReturnCommand)
    RD->>SRD: completeReturn(command)
    SRD->>DB: BEGIN
    SRD->>DB: validar venta/usuario y saldo reembolsable
    alt solicitud excede saldo o falla escritura
        SRD->>DB: ROLLBACK
        SRD-->>RD: excepción
        RD-->>RS: error de devolución
        RS-->>HC: mostrar error; venta original permanece intacta
    else válida
        SRD->>DB: INSERT sale_return y sale_return_line
        opt disposición RESTOCK
            SRD->>DB: UPDATE product.stock e INSERT movimiento RETURN
        end
        opt disposición DISCARD
            SRD->>SRD: no modificar existencias
        end
        SRD->>DB: COMMIT
        SRD-->>RD: ReturnReceipt
        RD-->>RS: ReturnReceipt
        RS-->>HC: ReturnReceipt
        HC-->>Usuario: mostrar/exportar comprobante
    end
```

`SalesHistoryService` consulta ventas y detalles; `ReturnService` maneja elegibilidad e ingreso. El registro original de venta no se actualiza.
