# Arquitectura prevista

## Migración a Rust en curso — 2026-12-03

La rama `rust` implementa un cliente de escritorio nativo con `eframe`/`egui` y `rusqlite` organizado en capas MVC: entrypoint (`bienestar_pos/src/main.rs`), controlador de estado y navegación (`controller/mod.rs`), vistas y tema visual (`view/theme.rs`, `view/login.rs`, `view/dashboard.rs`, `view/pos.rs`, `view/modals.rs`, `view/secondary.rs`), fachada de servicios (`service.rs`) y persistencia (`dao/sqlite_store.rs`). El workspace reutiliza `bienestar_pos_engine` para dinero, cantidades, pagos en efectivo y reglas del carrito. El inicio de sesión muestra tarjetas clicables de usuarios activos (`list_active_users`), verifica hashes `pbkdf2-sha256` compatibles con Java, acepta Enter y muestra errores. Las operaciones sensibles del POS y caja para `CAJERO` solicitan autorización auditada de `ADMIN`/`ENCARGADO` (`authorize_pos_override` en `cash_audit`). La ruta SQLite por defecto se resuelve dentro del repositorio y `BIENESTARPOS_DB` permite seleccionar otra. Se conserva la misma base SQLite para facilitar una transición gradual. El cliente espera que el esquema existente ya esté inicializado; todavía no realiza las migraciones de base de datos.

El cliente Rust soporta Dashboard, administración auditada de usuarios para ADMIN, CRUD básico de productos y clasificaciones, movimientos de inventario, apertura, checkout en efectivo/tarjeta/mixto, devoluciones parciales, corte X, cierre Z e historial. Las cuentas guardan hashes PBKDF2 compatibles; la administración audita alta, cambios, rol, estado y reset sin registrar secretos, y protege al último ADMIN activo. La apertura admite conteo opcional de 12 denominaciones, que debe igualar al fondo declarado y se guarda con turno/movimiento/auditoría en una transacción. El catálogo conserva rutas `image_path` relativas al directorio de datos, aunque todavía no ofrece selector ni preview. Los productos nuevos inician con stock cero; entradas/salidas/ajustes actualizan stock y ledger de forma atómica y se restringen a ADMIN/ENCARGADO. El motor valida la suma/método de pagos; `sale_payment` conserva importes por método y referencia, y solo el efectivo neto aplicado crea movimiento de caja. Las devoluciones validan cantidades pendientes y motivos, permiten reintegrar o descartar cada renglón, y reembolsan por efectivo/tarjeta/transferencia; solo efectivo sale de caja y la escritura de devolución/inventario/caja es atómica. Las ventas e informes quedan limitados por identidad para CAJERO; ADMIN/ENCARGADO consultan ventas y cortes globales. Las operaciones de caja se guardan con snapshots y auditoría, y el corte X deja abierto el turno. El cierre Z recalcula efectivo, valida y persiste 12 denominaciones, exige motivo si hay diferencia y guarda arqueo, reporte y cierre en una transacción. Pruebas SQLite en memoria verifican commit, rollback, idempotencia, pagos, usuarios, devoluciones y arqueos. Aún faltan otras capacidades listadas en `PLAN.md`. La arquitectura Java que sigue describe la versión funcional vigente; deja de ser la implementación primaria solamente después de verificar paridad.

El historial del port Rust exporta tickets HTML imprimibles de ventas y devoluciones con sus detalles persistidos, además de CSV UTF-8 de hasta 500 ventas filtradas por fechas inclusivas, resumen por método de pago y reporte diario. Estos agregados calculan operaciones, unidades, promedios, total y participación según corresponda, con el mismo periodo y alcance por rol. El renderer reutiliza las claves de presentación de `app_setting` compartidas con Java y embebe logos PNG/JPG desde `images/business/` tras confinar la ruta a la raíz de datos canónica y limitar su tamaño. El CSV escapa celdas y protege valores que parezcan fórmulas. El catálogo general de reportes y PDF siguen pendientes.

## Estado vigente — 2026-12-03

La aplicación implementa MVC por capas sobre Java 21, JavaFX/FXML/CSS, Maven, JDBC y SQLite. Catálogo, inventario, POS, historial, devoluciones, caja, usuarios, configuración, reportes y análisis cuentan con vistas/servicios y persistencia; `DashboardDao` alimenta el dashboard con métricas reales. `rust/pos_engine/` contiene una conversión independiente del motor de cálculo comercial.

La autorización se centraliza en servicios y permisos por rol (`ADMIN`, `ENCARGADO`, `CAJERO`). Operaciones restringidas del carrito requieren aprobación auditada. Ventas, devoluciones y operaciones críticas de caja usan transacciones; se conservan registros históricos. Los controladores coordinan interfaz y servicios, y las consultas JDBC pertenecen a los DAO.

El POS integra apertura/cierre de turno, pagos en efectivo/tarjeta/mixtos, movimientos y cortes X/Z. Devoluciones y cortes reutilizan componentes de diálogo. La suite automatizada más reciente registrada pasó el 2026-12-02 con 100 pruebas; QA visual e interactivo de JavaFX requiere un escritorio accesible y permanece pendiente.

## Estado actual

La etapa 1 creó una aplicación Maven modular Java 21+ con JavaFX, FXML, SQLite JDBC y JUnit. La compilación y pruebas unitarias pasan. La carga gráfica de JavaFX no se pudo comprobar porque el display disponible no es accesible desde el proceso.

La etapa 2 añade `DashboardSnapshot` como modelo de lectura y `DashboardService` como proveedor de estado del dashboard. `MainLayoutController` coordina navegación a vistas y estados pendientes; `DashboardController` formatea las métricas y presenta listas/gráfico sin inventar datos. El layout y dashboard se describen por FXML y comparten `css/app.css`.

La etapa 3 añade entidades de catálogo (`Product`, `Category`, `Subcategory`), contrato `ProductDao`, implementación `SqliteProductDao` y reglas de entrada en `ProductService`. El controlador `ProductCatalogController` coordina diálogos y tabla con esos servicios y no ejecuta SQL. `ProductImageStorage` encapsula selección/validación/copia de imágenes. SQLite impone unicidad y correspondencia de categoría/subcategoría.

La etapa 4 añade `InventoryItem`, `InventoryMovement` y `MovementType`, además del contrato `InventoryDao`, implementación SQLite y `InventoryService`. `SqliteInventoryDao` usa una transacción para leer el saldo, verificar usuario activo, actualizar el producto mediante comparación del saldo anterior e insertar el movimiento. Triggers prohíben editar o eliminar movimientos. `CurrentSession` conserva la identidad autenticada; si no hay usuarios, `FirstAdminController` permite establecer el primer administrador antes del login.

La etapa 5 añade `ShoppingCart`, `SaleCartLine`, `SaleLineRequest`, `PricedSaleLine`, `SaleCommand`, `SaleReceipt` y modelos de pago. `PosController` conecta búsqueda/lector, carrito, cobro y vista previa con `SaleService`; `SaleCalculator` y `CashPaymentProcessor` aplican reglas monetarias y validación de efectivo. `SaleService` valida asignaciones en efectivo/tarjeta/transferencia y la suma exacta al total. `SqliteSaleDao` registra un resumen por venta con importes asignados por método, referencia de tarjeta, detalles y descuento de existencias en una transacción única; solo el efectivo neto aplicado genera movimiento de caja. Una clave única de idempotencia evita duplicar una venta en reintentos. `ReceiptRenderer` prepara el ticket con desglose y `TicketExportService` lo exporta a HTML imprimible.

La etapa 6 añade filtros/modelos de consulta de venta, `SalesHistoryService`, `SalesHistoryController` y `sales.fxml`. La navegación de Ventas y Devoluciones abre la consulta persistida; desde una venta se ve el detalle, ticket, historial de devoluciones o formulario de devolución. `ReturnService` valida sesión/motivo/solicitud; `SqliteReturnDao` calcula saldo pendiente y registra cabecera/renglones sin editar la venta original. Su transacción incrementa stock y registra movimiento `RETURN` solo para disposición `RESTOCK`; `DISCARD` queda como disposición auditada sin movimiento de inventario. `ReturnReceiptRenderer` y `ReturnReceiptExportService` generan vista previa y comprobante HTML.

La etapa 7 incorpora JasperReports 7.1.1 y `jasperreports-pdf`. `ReportDefinition` registra 16 definiciones y las relaciona con recursos SQL; algunos resúmenes reutilizan la plantilla tabular común. `SqliteReportDao` ejecuta consultas parametrizadas contra SQLite y devuelve `ReportRow`; `ReportService` valida filtros, compila/cachea plantillas, rellena el `JasperPrint` y exporta PDF/CSV. El nombre comercial de la configuración se agrega como parámetro de plantilla. `ReportPreviewRenderer` usa `JRGraphics2DExporter` para producir imágenes por página, que `ReportsController` muestra en JavaFX junto a gráficas JavaFX alimentadas por las filas del mismo reporte. No se usa Swing.

La etapa 8 incorpora `AnalyticsDao`/`SqliteAnalyticsDao` para leer de SQLite totales reales de ventas, devoluciones, tendencia diaria y ventas por producto junto con stock/mínimo actual. `AnalyticsService` calcula indicadores y recomendación determinista; `AnalyticsController` coordina filtros, tabla/gráfica/resumen y el FXML dedicado. No llama a servicios externos. Un proveedor futuro debe ser opcional y separado del resultado estadístico verificable, enviar datos mínimos y gestionar credenciales fuera del código.

La revisión de navegación añadió `DashboardDao`/`SqliteDashboardDao` para que `DashboardService` consulte métricas reales de venta diaria, catálogo, inventario, productos vendidos, operaciones recientes y alertas. Se añadieron destinos independientes `categories.fxml`/`CategoriesController` y `returns.fxml`/`ReturnsController`; el primero delega CRUD a `ProductService` y el segundo delega consulta/devolución a `SalesHistoryService`/`ReturnService`, sin SQL en controladores.

La administración de usuarios se implementa con `ManagedUser`, `UserRole`, `Permission`, `UserAdministrationDao`/`SqliteUserAdministrationDao`, `UserManagementService` y `AccessControlService`; `UsersController` presenta el módulo. El DAO efectúa transacciones y vuelve a verificar que el actor sea ADMIN activo. `DatabaseInitializer` migra aditivamente el esquema a versión 6, añade nombres, bitácora inmutable y snapshots de cajero por venta. Los permisos son una política fija de aplicación: ADMIN accede a todos los permisos definidos; CAJERO accede a POS, lectura de productos e historial de sus propias ventas. El esquema acepta solamente esos dos roles.

Configuración usa `SettingsController`, `SettingsService`, `SettingsDao`/`SqliteSettingsDao` y los modelos `AppSettings`, `TicketConfiguration` y `DatabaseSystemInfo`. Guarda valores en `app_setting` existente en una transacción. Las preferencias de venta/ticket se integran a `PosController`, `SalesHistoryController`, `TicketExportService` y `ReceiptRenderer`; las alertas del Dashboard consultan la preferencia mediante el servicio. El estado del sistema consulta ruta/metadatos SQLite y `quick_check`. El respaldo invoca `SQLiteConnection.getDatabase().backup`, valida el archivo temporal y su esquema, y solo entonces lo mueve al destino. No existe restauración ni cambio de ruta activa desde la UI.

## Capas

```text
View (FXML + CSS)
        ↓ eventos / datos de presentación
Controller (coordinación de interfaz)
        ↓ llamadas
Service (reglas de negocio y transacciones de aplicación)
        ↓ interfaces de persistencia
DAO (JDBC, PreparedStatement)
        ↓
Base de datos relacional
```

El controlador de login delega en `AuthenticationService`, que consulta `UserDao`; `SqliteUserDao` usa consultas JDBC parametrizadas. La navegación JavaFX se centraliza en `NavigationManager`. La conexión provisional se concentra en `DatabaseConfig`/`DatabaseConnection` para facilitar el reemplazo por clases de conexión del profesor.

- **Model:** entidades y objetos de representación del dominio/datos.
- **View:** pantallas FXML, estilos CSS y recursos visuales; sin reglas de negocio.
- **Controller:** enlaza eventos y estado de presentación con servicios; sin SQL.
- **Service:** validaciones y reglas de negocio; coordina transacciones críticas y errores explícitos.
- **DAO:** consultas JDBC parametrizadas y mapeo de resultados; sin reglas de negocio.
- **Util:** utilidades reutilizables, incluyendo infraestructura estrictamente transversal.

## Requisitos de persistencia e integridad

- Usar transacciones JDBC y rollback ante fallos en operaciones críticas (por ejemplo, registrar una venta y descontar inventario).
- Conservar ventas y movimientos históricos; las correcciones deben quedar representadas mediante operaciones auditables.
- Evitar duplicados y estados parciales mediante restricciones de base de datos y validaciones apropiadas, definidas al diseñar el esquema.
- La versión inicial de POS no calcula impuestos: el precio de venta del catálogo se cobra como importe final comercial, sin desglose fiscal. La configuración `tax_mode=NONE` deja registrada esta política inicial.
- La salida de ticket incluye vista previa en texto, impresión vía `PrinterJob` y HTML local con estilos para navegador; la impresión física depende del entorno del usuario.
- Las devoluciones no eliminan ni modifican ventas. El importe devuelto se calcula desde el precio, descuento y cantidad del renglón vendido y queda registrado en un comprobante separado.
- Los reportes usan datos persistidos; sus consultas SQL viven en `reports/sql/{inventory,sales,returns,executive}` y las plantillas de diseño en `reports/{inventory,sales,returns,executive}`. El filtro de categoría/subcategoría sobre ventas usa la clasificación actual del producto, pues no hay snapshot histórico en las ventas existentes.
- La conexión del profesor tiene prioridad si está disponible; cualquier adaptador provisional debe quedar aislado y documentado.

## Pruebas automatizadas

JUnit 5 distingue pruebas unitarias (`@Tag("unit")`) de integración (`@Tag("integration")`). La suite unitaria prueba reglas y formatos; la de integración inicializa SQLite en una carpeta temporal por prueba y usa DAOs JDBC reales, además de probar transacciones, reportes y análisis. Comandos: `mvn -Punit-tests test`, `mvn -Pintegration-tests test` o `mvn test` para ambas. Las verificaciones estructurales FXML no sustituyen la carga de controles ni el QA visual en una sesión JavaFX con display.

La descripción académica y su matriz de requisitos mantenibles están en `docs/documentacion_academica/`; sus estados deben actualizarse cuando cambien el código o la evidencia. No constituye certificación ni dictamen de conformidad ISO.

Los diagramas Mermaid trazados a clases y flujos observados están en `docs/uml/`, agrupados por tipo. Las capacidades pendientes se anotan sin conectarlas como comportamiento implementado.

El manual de usuario (`docs/manual_usuario.md`) diferencia los flujos disponibles de los destinos pendientes y refleja limitaciones observadas en el código. El plan de evaluación UX (`docs/ux/`) es un protocolo con formatos en blanco: no contiene participantes, observaciones ni resultados inventados. Su ejecución requiere participantes reales, consentimiento y entorno aislado.

## Decisiones aún pendientes

- Estrategia de migraciones del esquema SQLite.
- Estructura exacta de paquetes y módulos Maven.
- API de conexión proporcionada por el profesor.
- Estrategia de almacenamiento de imágenes.
- Enfoque concreto para analítica y módulo a convertir a Rust.
- Mecanismo seguro para crear la primera cuenta administrativa; no se debe insertar un usuario con contraseña conocida por defecto.

## Control de caja — subetapas 10B–10H

El esquema SQLite está registrado como versión 11. `cash_session` representa un turno para una caja lógica inicial (`CAJA-1`) y un índice único parcial impide turnos abiertos simultáneos en esa terminal. `cash_movement` conserva movimientos monetarios inmutables, incluida categoría/referencia del gasto; `cash_audit` guarda acciones inmutables; `cash_x_report` y `cash_z_report` almacenan snapshots. `cash_opening_count_detail` conserva el desglose opcional de apertura y `sale_payment` conserva los importes por método en una fila por venta, con migración de recibos anteriores. El saldo suma solo efectivo neto aplicado; tarjeta y transferencia no alteran el arqueo. Triggers protegen cierres, snapshots y detalles de arqueo de cambios/borrado. `CashService` valida permisos y entradas, y `SqliteCashDao` realiza operaciones junto con auditoría en transacciones. Ventas nuevas exigen turno abierto y guardan `cash_session_id`; venta, efectivo e historial se escriben en la transacción de venta. Las devoluciones guardan `refund_method`; solo efectivo genera salida asociada al turno, atómica con devolución/inventario. Los métodos históricos se migran como `UNKNOWN`. `CashController`/`cash.fxml` muestran el turno y conectan apertura, movimientos, corte X, arqueo/corte Z e historial. El Z comprueba saldo y versión del libro de movimientos, registra denominaciones en `cash_count_detail` y cierra el turno en una transacción indivisible. El historial se limita por permisos y permite exportar HTML imprimible o usar `PrinterJob`.

El layout comprueba al iniciar que el turno abierto de `CAJA-1` pertenezca al usuario autenticado. Si no existe, carga la vista dedicada `cash-opening.fxml`/`CashOpeningController` para registrar el fondo inicial (y desglose opcional desplegable); al confirmar abre el POS y cancelar/`Cerrar sesión` devuelve al login. `CashService.currentForCurrentUser()` expone esta validación y el DAO de ventas filtra el turno en la transacción por `opened_by`, evitando atribuir ventas a un turno ajeno. Tanto el POS (`Opciones Gerenciales`) como `Control de caja` ofrecen el flujo `Cambio de turno`, que completa el arqueo/corte Z y cierra la sesión para el relevo de cajero.

La vista POS mantiene el carrito y la captura del escáner en pantalla; el catálogo se carga bajo demanda en un diálogo con resultados reales de `ProductService`, filtro de categoría y tarjetas con imagen segura o placeholder. Un `Timeline` JavaFX actualiza el reloj y se detiene cuando se desmonta la vista.

Las operaciones restringidas del carrito usan `PosAuthorizationService`: vuelve a autenticar una cuenta ADMIN distinta al cajero mediante `AuthenticationService`; `CashDao` registra el evento en el `cash_audit` inmutable, ligado al turno. La contraseña solo existe temporalmente como `char[]` y se limpia al terminar.

La pantalla POS delega entradas, retiros, X y Z a `CashService`. El retiro exige reautenticación administrativa y auditoría del motivo; X conserva su snapshot sin cerrar el turno; Z vuelve a validar saldo/libro dentro del servicio y deshabilita el cobro una vez cerrado.
# POS operativo

La vista principal mantiene `PosController` como coordinador de UI y delega catálogo, venta, permisos y caja en `ProductService`, `SaleService`, `PosAuthorizationService` y `CashService`. La cabecera obtiene identidad de `CurrentSession` y turno desde `CashService`; el reloj JavaFX usa `Timeline` en el hilo de aplicación y se detiene al retirar la vista. Los accesos a catálogo/control de caja llaman a la navegación y permisos ya instalados, sin crear otra persistencia.

El diálogo de catálogo consulta cada cambio de texto/categoría por `ProductService` y muestra productos en `TableView`; el controlador conecta selección, flechas/Enter/Escape y restringe selección/agregado para filas sin stock. El lector conserva el flujo sin diálogo y resuelve coincidencia exacta por barcode o código interno antes de invocar el carrito.
