# Secuencia: entrada, salida o ajuste de inventario

```mermaid
sequenceDiagram
    actor Usuario
    participant IC as InventoryController
    participant IS as InventoryService
    participant CS as CurrentSession
    participant ID as InventoryDao
    participant SID as SqliteInventoryDao
    participant DB as SQLite

    Usuario->>IC: seleccionar producto, tipo, cantidad y motivo
    IC->>IC: showMovementForm(type)
    Usuario->>IC: confirmar movimiento
    IC->>IS: applyFromSession(productId, type, quantity, reason, reference)
    IS->>CS: requireUser()
    CS-->>IS: User
    IS->>IS: apply(..., userId, ...): validar datos
    IS->>ID: applyMovement(...)
    ID->>SID: applyMovement(...)
    SID->>DB: BEGIN; validar usuario y leer stock
    DB-->>SID: saldo anterior
    SID->>SID: calcular saldo según MovementType
    alt datos inválidos o saldo resultante negativo
        SID->>DB: ROLLBACK
        SID-->>ID: excepción de persistencia
        ID-->>IS: error
        IS-->>IC: error de operación
        IC-->>Usuario: mostrar validación/error
    else movimiento permitido
        SID->>DB: UPDATE product.stock con saldo anterior como condición
        SID->>DB: INSERT inventory_movement
        SID->>DB: COMMIT
        SID-->>ID: InventoryMovement
        ID-->>IS: InventoryMovement
        IS-->>IC: InventoryMovement
        IC-->>Usuario: cerrar formulario y refrescar stock/historial
    end
```

Los tipos de ajuste existentes son `ADJUSTMENT_INCREASE` y `ADJUSTMENT_DECREASE`; la misma operación también procesa `ENTRY` y `EXIT`.
