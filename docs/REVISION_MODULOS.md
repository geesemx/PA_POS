# Revisión de módulos y navegación

**Fecha:** 2026-11-26  
**Alcance:** inspección de `AGENTS.md`, progreso/plan, shell y navegación, FXML/controladores, DAO/servicios y esquema SQLite; correcciones para ventas/devoluciones/categorías y Dashboard.  
**Límite de verificación:** no se pudo abrir una sesión JavaFX gráfica en este entorno. La carga de recursos se verificó estructuralmente (XML, recursos y bindings), no con una ventana interactiva.

## Hallazgos y correcciones

| Módulo | Estado tras revisión | Hallazgo/corrección y evidencia |
|---|---|---|
| Dashboard | Conectado a SQLite | `DashboardService` antes devolvía `DashboardSnapshot.empty()` pese a que ventas, catálogo e inventario ya existen. Se agregó `DashboardDao`/`SqliteDashboardDao`; ahora consulta venta y número de operaciones del día, productos activos, bajo stock, agotados, ventas por hora, cinco más vendidos, ocho recientes y hasta diez alertas. Integración SQLite prueba agregados y alertas. |
| Punto de venta | Funcionalidad persistente implementada; QA gráfico pendiente | Búsqueda, carrito, pago en efectivo, venta atómica, inventario, movimientos y ticket se mantienen. No se modificó el flujo. Persistencia/reglas cubiertas por pruebas de etapas anteriores. |
| Productos | Funcionalidad persistente implementada | CRUD, búsqueda, validación, imágenes y baja lógica conservados. Categorías/subcategorías ya podían administrarse desde el diálogo del catálogo; ahora también tienen destino dedicado en el sidebar. |
| Categorías | Vista dedicada conectada | La navegación abría un estado pendiente. Se creó `categories.fxml`/`CategoriesController` usando `ProductService` y `SqliteProductDao`: listado/consulta, búsqueda, alta, edición, baja y activación; subcategorías ligadas a la categoría seleccionada con acciones equivalentes. El servicio valida existencia y categoría activa; restricciones SQLite conservan unicidad/relaciones. |
| Inventario | Funcionalidad persistente implementada | Consulta, filtros, movimientos auditables y reglas de stock no negativo siguen en `InventoryController`/`InventoryService`/DAO. Pruebas existentes pasan en la suite final. |
| Ventas | Vista de historial independiente | Continúa cargando `sales.fxml` y `SalesHistoryController`, con búsqueda, fechas, tipo de pago, detalle y ticket. Ya no comparte la vista del sidebar de Devoluciones. Puede iniciar una devolución desde una venta como atajo compatible. |
| Devoluciones | Vista propia conectada a persistencia existente | La ruta anterior cargaba literalmente `sales.fxml` con distinto título. Se creó `returns.fxml`/`ReturnsController`: búsqueda por folio/cajero y fechas, líneas disponibles con saldo, registro parcial/total, cantidad, motivo, disposición, confirmación/importe, responsable/fecha del servicio/DAO, historial por venta, detalle y comprobante HTML. `ReturnedSaleLine` expone también el saldo de reembolso para que las devoluciones parciales posteriores estimen el remanente real con redondeo. No se alteró el esquema porque `sale_return` y `sale_return_line` ya soportan esos datos y el DAO hace la operación atómica. |
| Reportes | Funcionalidad persistente implementada | 13 diseños JasperReports, filtros, vista previa y PDF conectados. Pruebas previas/actuales incluyen generación, render y exportación. |
| Análisis inteligente | Funcionalidad local implementada | Consulta persistida con rango temporal, tendencias y sugerencias deterministas; no depende de API externa. Pruebas cubren las reglas analíticas. |
| Usuarios | Parcial; gestión administrativa pendiente | Login y alta segura del primer administrador existen. El destino **Usuarios** continúa marcado expresamente como pendiente: no hay consulta/alta/baja/cambio de roles desde UI ni autorización por rol completa. No se presentó ese estado como funcionalidad disponible. |
| Configuración | Parcial; pantalla avanzada pendiente | SQLite tiene configuración interna (`schema_version`, `tax_mode`), pero el destino **Configuración** permanece marcado como pendiente. No se expone edición de negocio, logo o preferencias desde UI. |

## Navegación y recursos

- `NavigationManager` conserva rutas de classpath para login, alta inicial y layout principal; no usa rutas de archivos locales. Los destinos internos se resuelven desde `MainLayoutController`.
- Ventas carga `/fxml/sales.fxml`; Devoluciones carga `/fxml/returns.fxml`; Categorías carga `/fxml/categories.fxml`. Cada recurso declara un controlador distinto donde corresponde y actualiza título/subtítulo/estado del sidebar al cambiar.
- `FxmlResourcesTest` verifica que los XML nuevos y existentes sean válidos, los recursos estén, `fx:id` y manejadores tengan declaraciones compatibles y los destinos de Ventas/Devoluciones no usen el mismo controlador.
- Los mensajes `placeholder` en tablas son estados vacíos que cambian cuando hay datos, no sustitutos de operaciones. El único estado explícitamente pendiente de navegación permanece en Usuarios y Configuración.
- Los `StringConverter.fromString(...)` que retornan `null` son de ComboBox de selección no editable: la UI presenta y selecciona objetos del DAO, no convierte texto libre en entidades. No son acciones de guardar vacías.

## Funcionalidades que siguen pendientes o no verificadas

- Gestión de usuarios y permisos por rol; el rol se conserva, pero el código actual no implementa una política de autorización integral.
- Pantalla de configuración del negocio/preferencias.
- QA manual visual/interactivo JavaFX de las vistas nuevas y existentes en un entorno gráfico accesible.
- Prueba integral automatizada del controlador JavaFX de devolución; las reglas de negocio, DAOs, transacciones e historial se cubren en pruebas de servicio/integración y el nuevo FXML en verificación estructural.
- Impresión física: depende del escritorio/impresora del usuario; se conserva exportación HTML/PDF donde existe.

## Pruebas ejecutadas

- `mvn clean test`: compiló 93 fuentes de producción; la verificación final pasó con 51 pruebas, 0 fallas, 0 errores y 0 omitidas. Durante una ejecución anterior una aserción de integración comparó `BigDecimal` `30` con `30.00` usando escala sensible; se corrigió a comparación numérica (`compareTo`).
- `mvn -Dtest=SqliteDashboardDaoIntegrationTest test`: BUILD SUCCESS, 1 prueba; verificó totales de venta del día, número de ventas, tendencia, top, recientes y alertas de inventario desde SQLite temporal.
- La suite final contiene pruebas unitarias, integraciones SQLite, reportes, devoluciones, catálogo, Dashboard y verificación estructural de vistas.
- No se hizo arranque visual: el entorno no tiene display JavaFX utilizable. Las comprobaciones de FXML no deben confundirse con una prueba manual de navegación.
