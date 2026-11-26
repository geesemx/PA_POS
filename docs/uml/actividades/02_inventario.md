# Actividades: movimientos de inventario

```mermaid
flowchart TD
    A([Inicio]) --> B[InventoryController.showMovementForm]
    B --> C[Seleccionar producto, tipo y cantidad; escribir motivo]
    C --> D{Tipo de movimiento}
    D -- Entrada --> E[MovementType.ENTRY]
    D -- Salida --> F[MovementType.EXIT]
    D -- Ajuste positivo --> G[MovementType.ADJUSTMENT_INCREASE]
    D -- Ajuste negativo --> H[MovementType.ADJUSTMENT_DECREASE]
    E --> I[InventoryService.applyFromSession]
    F --> I
    G --> I
    H --> I
    I --> J[Obtener usuario de CurrentSession]
    J --> K[Validar producto, cantidad, motivo, referencia y usuario]
    K --> L{Entrada válida}
    L -- No --> M[Mostrar validación; no cambiar stock]
    M --> Z([Fin])
    L -- Sí --> N[InventoryDao.applyMovement]
    N --> O[SqliteInventoryDao inicia transacción]
    O --> P[Calcular saldo anterior y nuevo]
    P --> Q{Saldo nuevo no negativo y escritura válida}
    Q -- No --> R[Rollback y reportar error]
    R --> Z
    Q -- Sí --> S[Actualizar product.stock e insertar inventory_movement]
    S --> T[Commit]
    T --> U[Refrescar existencias e historial]
    U --> Z
```

`InventoryService.applyFromSession` no acepta un usuario externo: toma el usuario autenticado. `ADJUSTMENT_INCREASE` y `ADJUSTMENT_DECREASE` son los tipos existentes; el ajuste se expresa mediante la cantidad indicada y el tipo.
