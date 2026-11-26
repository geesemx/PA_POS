# Actividad: devolución

```mermaid
flowchart TD
    A([Inicio]) --> B[SalesHistoryController consulta historial]
    B --> C[Seleccionar venta y openReturnDialog]
    C --> D[ReturnService.returnableLines]
    D --> E[Elegir renglones, cantidad y disposición; ingresar motivo]
    E --> F[ReturnService.process]
    F --> G{Sesión, motivo, líneas y renglones válidos}
    G -- No --> H[Mostrar validación; no registrar devolución]
    H --> E
    G -- Sí --> I[Crear ReturnCommand con usuario actual]
    I --> J[ReturnDao.completeReturn]
    J --> K[SqliteReturnDao inicia transacción]
    K --> L[Validar venta, vínculo, cantidad pendiente y reembolso]
    L --> M{Cantidad dentro del saldo reembolsable}
    M -- No --> N[Rollback y mostrar error]
    N --> E
    M -- Sí --> O[Insertar cabecera y renglones de devolución]
    O --> P{Disposición por renglón}
    P -- RESTOCK --> Q[Incrementar existencias y registrar movimiento RETURN]
    P -- DISCARD --> R[Registrar disposición sin incrementar existencias]
    Q --> S{Todas las escrituras correctas}
    R --> S
    S -- No --> N
    S -- Sí --> T[Commit y devolver ReturnReceipt]
    T --> U[Mostrar/exportar comprobante]
    U --> Z([Fin])
```

La venta original no se modifica. Cabecera, renglones y cambios de stock quedan dentro de la operación JDBC transaccional.
