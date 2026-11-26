# Casos de uso

Vista general de funciones actuales. Los nodos punteados son capacidades visibles como pendientes o no implementadas en el código revisado.

```mermaid
flowchart LR
    usuario[Usuario de la aplicación]
    primerUso[Usuario en primer uso]

    subgraph POS[BienestarPOS de escritorio]
        login([Iniciar sesión])
        bootstrap([Crear primer administrador])
        catalogo([Consultar y mantener productos])
        clasificar([Mantener categorías y subcategorías desde catálogo])
        inventario([Consultar inventario e historial])
        movimiento([Registrar entrada, salida o ajuste])
        vender([Buscar productos y preparar carrito])
        cobrar([Cobrar en efectivo y finalizar venta])
        ticket([Consultar y exportar ticket HTML])
        ventas([Consultar historial y detalles de ventas])
        devolver([Registrar devolución parcial o total])
        informe([Generar informe y exportar PDF])
        analisis([Consultar análisis y sugerencia de reabastecimiento])
        dashboard([Consultar dashboard con métricas reales])
        administrar([Administrar usuarios y permisos])
        pagoAlterno([Cobrar con tarjeta o transferencia])
    end

    primerUso --> bootstrap
    usuario --> login
    usuario --> catalogo
    usuario --> clasificar
    usuario --> inventario
    usuario --> movimiento
    usuario --> vender
    usuario --> cobrar
    usuario --> ticket
    usuario --> ventas
    usuario --> devolver
    usuario --> informe
    usuario --> analisis
    usuario -. pendiente .-> dashboard
    usuario -. pendiente .-> administrar
    usuario -. pendiente .-> pagoAlterno

    classDef pending stroke-dasharray: 5 5,color:#64748B;
    class dashboard,administrar,pagoAlterno pending;
```

**Nota de alcance:** en el código el rol se guarda y se presenta, pero no existe autorización por rol; por eso se usa un actor genérico y no se atribuyen operaciones exclusivas a `ADMIN` o `CAJERO`. La administración de categorías está dentro del catálogo de productos; el destino Sidebar “Categorías” muestra un estado pendiente. El pago implementado en el flujo de caja es efectivo.
