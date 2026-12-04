# Progreso real

## Rediseño visual y paridad UX Java→Rust (`bienestar_pos`) — 2026-12-03

- Se refactorizó el cliente de escritorio Rust (`rust/bienestar_pos/src/`) en capas MVC limpias: `controller/mod.rs`, `view/theme.rs`, `view/login.rs`, `view/dashboard.rs`, `view/pos.rs`, `view/modals.rs`, `view/secondary.rs`, `service.rs` y `dao/sqlite_store.rs`, conservando `main.rs` como entrypoint nativo `eframe`.
- Se implementó el tema visual claro **Bienestar POS** en `egui` (`#F3F5F8` fondo, `#FFFFFF` tarjetas redondeadas con borde `#E2E8F0`, verde esmeralda `#0B7A5C`, acentos menta `#DCF5EB`/`#E6F7EF`, tipografía `#0F1E36` y badges semánticos) sin barra lateral en ninguna vista.
- **Login con tarjetas clicables:** consulta `list_active_users()` desde SQLite y muestra cuentas activas con avatar de iniciales por rol, badge (`Administrador`/`Encargado`/`Cajero`) y `@usuario`; Enter envía el formulario.
- **Apertura de Caja (flujo OXXO):** obligatoria para `CAJERO`/`ENCARGADO` y opcional para `ADMIN` (quien aterriza en Dashboard y puede volver con `← Volver al Dashboard`); incluye franja de turno, campo `$ Fondo inicial`, botones rápidos (`$500`, `$1,000`, `$1,500`, `$2,000`) y desglose opcional de 12 denominaciones.
- **Dashboard ejecutivo:** tarjeta hero con accesos rápidos, 5 KPIs con franja superior de color, gráfica de barras de ventas diarias dibujada con `egui::Painter`, top 5 de productos más vendidos, ventas recientes y alertas de inventario desde SQLite.
- **POS de 2 columnas en pantalla completa:** barra superior blanca (`WB Bienestar POS`, píldora central `● Cajero · CAJA-1 · Esperado`), lector de código de barras con `Enter`, carrito con círculos verdes de cantidad y atajos de teclado (`F12`, `↑↓→←`, `Supr`), y catálogo integrado con buscador, píldoras horizontales de categoría y tarjetas visuales de producto con badge de stock.
- **Modales con paridad Java:** `Cobrar Venta (F12)` de 2 columnas con cambio en vivo, `Autorización de Supervisor` con tarjetas clicables (`ADMIN`/`ENCARGADO`) y registro `POS_AUTH_*` en `cash_audit`, `Opciones Gerenciales` en 2 grupos sin redundancias, `Corte X` estructurado visual (no JSON crudo), `Arqueo y Corte Z` con 3 KPIs + 2 columnas `BILLETES`/`MONEDAS` con steppers `− [0] +` y opción de cambio de turno, movimientos de caja (`Entrada`/`Retiro`/`Gasto`), y `Devoluciones` en 2 pestañas (`Nueva Devolución` con vista previa y modal interactivo + `Historial de Devoluciones (N)` siempre persistido).
- **Verificación:** `cargo check --manifest-path rust/Cargo.toml --offline` y `cargo test --manifest-path rust/Cargo.toml --offline` — **31 pruebas aprobadas** (26 en `bienestar_pos`, incluyendo pruebas nuevas para `list_active_users`, `authorize_pos_override`, `current_cash_session_summary` y `record_cash_movement`; 5 en `bienestar_pos_engine`), 0 fallas. La verificación visual directa en ventana gráfica depende del escritorio del usuario.

## Inicio de migración de la aplicación de escritorio a Rust — 2026-12-03

- Se creó y activó la rama `rust`. La aplicación original Java se conserva mientras se migra la funcionalidad; todavía no se sustituye porque el port no tiene paridad.
- Corrección del login tras reporte de usuario: la base predeterminada ahora se resuelve bajo el repositorio sin depender del directorio actual, Enter envía el formulario y los errores de autenticación/conexión aparecen en la vista. Se verificó un hash PBKDF2 generado por la implementación Java y se añadió una prueba de resolución de ruta.
- Se añadió el workspace Cargo `rust/` y el cliente desktop `rust/bienestar_pos/` con eframe y rusqlite. Abre la base SQLite existente (`BIENESTARPOS_DB`; por defecto `data/bienestarpos.db`), valida credenciales con el formato PBKDF2-HMAC-SHA256, permite abrir turno propio y ofrece consulta del catálogo/carrito usando `bienestar_pos_engine`. Dashboard consulta de SQLite las ventas del día, productos activos y alertas de stock.
- Se habilitó checkout en efectivo con precio/stock revalidados bajo `BEGIN IMMEDIATE`, sesión abierta del usuario, clave de idempotencia y escritura transaccional de venta, líneas, pago, stock, movimiento de inventario, movimiento de efectivo y auditoría. El fondo de apertura también escribe turno/movimiento/auditoría atómicamente.
- Se agregó cierre Z básico atómico: recalcula efectivo desde el libro de movimientos, registra snapshot, efectivo esperado/contado y diferencia, exige motivo de descuadre y cierra el turno junto con la auditoría. Aún no tiene arqueo por denominación.
- Se agregó corte X como snapshot inmutable que no cierra el turno, auditoría para el corte y vistas de historial de ventas, movimientos, cortes X y Z. La consulta filtra las ventas/cortes del CAJERO a su propia identidad; ADMIN y ENCARGADO consultan cortes y ventas globales.
- Se portaron entradas, salidas y ajustes positivos/negativos de inventario, con autorización ADMIN/ENCARGADO, cantidad/motivo/referencia validados, stock no negativo y ledger inmutable actualizado dentro de una transacción. La vista incluye existencias y movimientos recientes reales.
- Se añadió gestión de productos disponible para ADMIN: alta, edición, baja lógica/reactivación, validación de categoría/subcategoría y precios. Los nuevos productos empiezan con stock cero para que las existencias se registren por el ledger de inventario.
- Se añadió gestión ADMIN de categorías/subcategorías en Rust: alta/edición, desactivación lógica/reactivación, filtro de inactivas y baja transaccional en cascada de subcategorías/productos al desactivar una categoría. Reactivar la categoría deja sus dependencias inactivas, recuperables explícitamente.
- Se portó la persistencia y lectura de `image_path` del catálogo Rust, manteniendo rutas relativas existentes y mostrando disponibilidad local de la imagen en la lista ADMIN. El selector/copiado/preview de imágenes queda pendiente: `image` y `rfd` no estaban en la caché y el entorno no pudo resolver crates.io; no se añadieron dependencias no verificadas.
- Se añadieron cobros en efectivo, tarjeta y mixto: validación exacta vía `pos_engine`, método/importes/referencia en `sale_payment` y movimiento/auditoría de caja solo por el efectivo neto aplicado. Los cobros totalmente electrónicos quedan auditados sin crear movimiento de efectivo.
- Se completó el arqueo Z por 12 denominaciones de billetes/monedas: valida códigos, valores canónicos y cantidades, calcula el efectivo contado y persiste detalle inmutable vinculado al reporte Z, en la misma transacción que cierra el turno. El snapshot incluye el desglose.
- Se agregó desglose opcional de apertura con las mismas 12 denominaciones. Si se activa, la suma debe igualar el fondo inicial; cantidades, turno, movimiento y auditoría se validan/persisten atómicamente.
- Se añadió administración ADMIN de cuentas en Rust: búsqueda, alta, edición de datos/rol, baja lógica/reactivación, restablecimiento PBKDF2 y auditoría. La capa SQLite exige actor ADMIN, protege la cuenta activa del único administrador y ejecuta cambios/auditoría transaccionalmente; las contraseñas nunca se guardan en eventos.
- Se agregó el flujo de devoluciones Rust: consulta de cantidades pendientes, devoluciones parciales/repetidas, reintegro o descarte, reembolsos en efectivo/tarjeta/transferencia e historial con alcance por cajero. Caja solo registra salidas por reembolsos en efectivo disponibles; encabezado, renglones, inventario, caja y auditoría se guardan con transacción/rollback.
- El historial Rust exporta tickets HTML imprimibles desde venta, renglones y pagos persistidos. Aplica las preferencias de `app_setting`, incluyendo marca textual, papel y visibilidad. También incrusta logos PNG/JPG locales de `images/business/` con ruta confinada al directorio de datos y límite de 8 MiB; rutas fuera del área, enlaces fuera de ella, extensiones/formato no admitidos y archivos faltantes usan el distintivo `B`.
- Se añadió exportación HTML de comprobantes de devolución desde el historial: folio y venta origen, fecha, usuario, motivo, productos, cantidades, disposición y reembolso. ADMIN/ENCARGADO pueden consultar todas; CAJERO solo devoluciones de sus ventas o registradas por su usuario. Se aplican los datos de negocio y logo local cuando están configurados.
- El historial ahora filtra ventas por fecha inicial/final inclusivas (`AAAA-MM-DD`), con validación gregoriana y rechazo de intervalos invertidos. El filtro comparte resultados con la exportación CSV, que produce hasta 500 ventas en el periodo (o recientes si no se especifican fechas), conserva el alcance por rol y escapa las celdas.
- Se añadió el resumen de ventas por clasificación de método de pago (efectivo, tarjeta, transferencia y mixto), con operaciones, unidades, promedio, importe y participación, respetando el mismo periodo y rol.
- Se añadió el reporte de ventas diarias: agrupa por fecha y presenta número de operaciones, unidades, promedio por venta e importe, usando exactamente el mismo rango y alcance por rol.
- Continúan pendientes en Rust selector y preview de imágenes de producto, reportes Jasper/PDF, configuración general y análisis. Java sigue siendo la aplicación completa hasta alcanzar paridad.
- Verificación más reciente: `cargo check --manifest-path rust/Cargo.toml -p bienestar_pos --offline`, `cargo test --manifest-path rust/Cargo.toml --offline` — 29 pruebas aprobadas (24 del cliente, 5 del motor), 0 fallas — y `git diff --check` pasaron. Incluye vector PBKDF2 producido por Java y resolución de la base al margen del directorio de ejecución. No se pudo probar el formulario gráficamente en la sesión del usuario.

## Mantenimiento de caja, devoluciones y dashboard — 2026-12-03

- Se revisaron los cambios recientes del repositorio: diálogos de corte X/Z en pantalla completa, componentes de diálogo para devoluciones, autorización de supervisor para opciones gerenciales y actualización del dashboard.
- El POS conserva el flujo de caja documentado: turnos, ventas/devoluciones asociadas, cortes X/Z, permisos y auditoría. Los componentes de diálogo reutilizan servicios existentes; el Dashboard se alimenta de métricas persistidas en SQLite.
- Esta revisión actualiza los resúmenes de alcance y arquitectura. No se ejecutó Maven ni una sesión JavaFX gráfica; la evidencia automatizada previa registrada sigue siendo `mvn test` con 100 pruebas aprobadas (2026-12-02). QA visual en escritorio sigue pendiente.

## Conservación de pantalla completa y estado maximizado entre vistas — 2026-12-02

- **Causa raíz corregida**: `NavigationManager.show(...)` creaba un `new Scene(root, width, height)` y llamaba a `stage.setScene(scene)` en cada transición (`showHome()`, `showLogin()`, `showFirstAdmin()`), lo que en JavaFX/Windows redimensionaba el `Stage` a `1100×720` o `720×640` y sacaba la ventana del modo maximizado/pantalla completa al iniciar sesión, cerrar sesión o finalizar un Corte Z con cambio de turno.
- **Corrección (`NavigationManager`)**: ahora reutiliza el `Scene` activo sustituyendo únicamente su nodo raíz (`existingScene.setRoot(root)`), conserva el estado `isFullScreen()` e `isMaximized()` sin redimensionar la ventana, y en modo ventana normal amplía solo si la vista requiere mayor tamaño sin encoger ventanas ya agrandadas ni desbordar los límites visuales del monitor.
- **Verificación**: `NavigationManagerTest` (4 pruebas, incluyendo verificación real de `Stage` JavaFX maximizado y en pantalla completa al pasar de Login → Home → Login) y suite completa `mvn test` — **BUILD SUCCESS, 100 pruebas ejecutadas, 0 fallas/errores**.

## Documento Integrador Final en formato Word (`.docx`) — 2026-11-29

- Se generó `docs/Documento_Integrador_BienestarPOS.docx` siguiendo la estructura del PDF del Proyecto Integrador Final (ISO/IEC/IEEE 29148 e ISO/IEC 25010): Portada, Capítulos 1 a 9 (Introducción, Análisis del Negocio, Requisitos RF/RNF, UML, Diseño de Interfaces y UX, Arquitectura MVC y SQLite v12, Evidencia de IA, Evidencia de Conversión Java→Rust y Conclusiones), Anexo A (Manual de Usuario completo) y Anexo B (Guion para video de 10–20 min y matriz de rúbrica de 100 pts).
- Verificación: archivo OpenXML validado estructuralmente (ZIP y todos los XML/rels bien formados, 25.4 KB). La apertura visual en LibreOffice/Word queda para revisión directa en escritorio (LibreOffice headless bloqueado en sandbox).

## Conversión de módulo Java a Rust (`bienestar_pos_engine`) — 2026-11-29

- Se convirtió el núcleo de cálculo comercial del POS (`SaleCalculator`, `ShoppingCart`, `CashPaymentProcessor` y consolidación de pagos mixtos) a un crate Rust independiente sin dependencias externas en `rust/pos_engine/`.
- Se implementó aritmética de punto fijo exacta sobre `i128` (`Money`, `Quantity`, `DiscountPercent`, `div_half_up`) con el mismo redondeo `HALF_UP` que `BigDecimal` en Java, errores tipados (`PosError`), demostración CLI (`src/main.rs`) y suite de pruebas en `tests/pos_engine_tests.rs`.
- Verificación: `cargo test --manifest-path rust/pos_engine/Cargo.toml` — 5 pruebas aprobadas, 0 fallas; `cargo run --manifest-path rust/pos_engine/Cargo.toml` ejecutó el escenario de venta con efectivo y pago mixto correctamente.

## Rediseño visual Bienestar POS y flujo OXXO (4 pantallas) — 2026-11-29

- **Pantalla principal POS (`pos.fxml` + `PosController` + `app.css`)**: encabezado blanco con logo circular verde `WB`, título `Bienestar` + pill `POS` y fecha/hora en vivo; columna izquierda con barra de escaneo pill verde (`Enter ↵`) y tarjeta `Artículos en venta` usando `ListView` con celdas estilizadas (círculo verde de cantidad, nombre, precio unitario e importe total, más banner verde solo cuando existe descuento real); columna derecha con indicador de cajero/turno, botón `Buscar (F2)`, teclado numérico 4×4 funcional (`0-9`, `00`, `.`, `×` con autorización Admin, `⌫`, `C`, `Subtotal`) conectado al cálculo en vivo de `TOTAL | PAGO | CAMBIO`, `Opciones Gerenciales` y `Cancelar venta`.
- **Modal Buscar Producto (`F2`)**: encabezado estilizado con badge `F2`, barra de búsqueda con botón limpiar, pills horizontales de categorías reales (`Todos` + categorías activas de SQLite), tabla con badges de existencia (verde, ámbar bajo stock, rojo agotado deshabilitado) y pie con atajos `[↑↓] Navegar`, `[Enter] Agregar`, `[Esc] Cerrar`.
- **Modal Cobrar Venta (`F12`)**: diseño en dos columnas con resumen (`Subtotal`, `Descuento`, `TOTAL A PAGAR`), selector segmentado (`Efectivo`, `Tarjeta`, `Mixto`), opción funcional `Imprimir ticket automáticamente`, campo grande de `Monto recibido` (prellenado desde el teclado numérico si se capturó), botones rápidos (`Exacto`, `$100`, `$200`, `$500`) y caja verde de `CAMBIO A ENTREGAR` (o aviso de monto faltante).
- **Pantalla Apertura de Caja (`cash-opening.fxml` + `CashOpeningController`) y Cambio de Turno**: vista dedicada mostrada automáticamente al iniciar sesión sin turno abierto, con barra superior `Bienestar POS`, tarjeta centrada, barra de turno (`Cajero`, `Caja`, `Turno` Matutino/Vespertino/Nocturno), campo de fondo inicial con botones rápidos (`$500`, `$1,000`, `$1,500`, `$2,000`), panel desplegable `Desglosar billetes` persistente, observaciones y botones `Cerrar sesión` / `Abrir Caja e Iniciar Turno`. Se añadió acción dedicada **Cambio de turno (Corte Z y cerrar sesión)** tanto en `Opciones Gerenciales` del POS como en `Control de caja`.
- **Ajustes tras revisión visual (2026-11-29)**: se ocultaron el sidebar y la barra superior externa en modo POS y Apertura de Caja (`MainLayoutController.setFullScreenPosShell`) añadiendo botón `← Volver al POS` al visitar otros módulos; se movió el indicador de cajero/caja/turno a la barra superior de `pos.fxml` para evitar colisión con `Buscar producto (F2)`; se corrigió el despacho de acciones de `Opciones Gerenciales` (`Dialog<Runnable>` ejecutado tras cerrar el modal) y se incorporaron accesos directos a `Control de caja`, `Consultar productos`, `Historial de ventas`, `Panel administrativo` (ADMIN) y `Cerrar sesión`.
- **Catálogo visual en cuadros, control por flechas y eliminación total de sidebars (2026-11-29)**:
  - Se eliminó por completo el sidebar lateral en `main-layout.fxml` / `MainLayoutController`, sustituyéndolo por una barra superior horizontal estilo Bienestar POS (solo visible fuera de POS y Apertura de Caja, con botón `← Punto de venta` y pills de navegación según rol).
  - En `pos.fxml` / `PosController` se eliminó el teclado numérico en pantalla y se integró el catálogo visual en cuadros (`FlowPane` con imagen del producto desde `data/` o placeholder, badge de existencia, código y precio, búsqueda dinámica `F2` y pills de categorías).
  - Control de teclado en el carrito: `↑`/`↓` selecciona artículos, `→` incrementa `+1` la cantidad y `←` disminuye `-1` exigiendo autorización de administrador auditada (`DECREASE_QUANTITY` o `REMOVE_PRODUCT` si llega a cero).
  - Se unificó la hoja de estilos `app.css` a la paleta verde esmeralda/blanco de Bienestar POS para todos los menús, login, tablas, pestañas, tarjetas y reportes.
- **Rol `ENCARGADO` y POS opcional para `ADMIN` (2026-11-29)**:
  - Se agregó `UserRole.ENCARGADO` ("Encargado") y migración idempotente de esquema SQLite a versión 12 (`DatabaseInitializer.migrateAppUserRoles`) ampliando `app_user.role` a `('ADMIN', 'ENCARGADO', 'CAJERO')` sin alterar registros previos (preservando estado inactivo para `active` nulo legado).
  - `AccessControlService`, `PosAuthorizationService` y `SqliteCashDao` conceden a `ENCARGADO` acceso a POS, devoluciones (`RETURNS`), historial de cortes (`CASH_HISTORY_ALL`), retiros de caja y facultad para autorizar cancelaciones/descuentos/retiros de cajeros.
  - `MainLayoutController` dirige a `ADMIN` directamente al **Dashboard** al iniciar sesión sin obligar apertura de caja; entrar al POS desde la barra superior es opcional y ofrece `← Volver al Dashboard` si aún no abre turno.
- **Verificación**: `mvn test` — BUILD SUCCESS, 96 pruebas ejecutadas, 0 fallas/errores; `git diff --check` limpio. QA visual en escritorio JavaFX sigue pendiente por falta de display accesible en este entorno.

## Cobro con efectivo, tarjeta y pago mixto — 2026-11-29

- La ventana F12 permite efectivo, tarjeta o mixto; muestra total, importes por método, referencia opcional de tarjeta, cambio y monto faltante. El servicio valida suma exacta, evita pagos duplicados/inválidos y conserva idempotencia del checkout.
- La migración aditiva a esquema 11 amplía `sale_payment` y migra los pagos anteriores a sus columnas de asignación. Historial, reportes por método, ticket y exportación muestran el pago mixto sin duplicar ventas.
- La caja registra únicamente efectivo aplicado neto del cambio; tarjeta/transferencia no aumentan saldo. X/Z resumen ventas por método y total de venta.
- Pruebas añadidas para migración de pago histórico, tarjeta y mixto, referencias, efectivo neto, búsqueda por método y rechazo de asignaciones incompletas. Verificación final: `mvn clean test` — BUILD SUCCESS, 94 pruebas, 0 fallas/errores; QA gráfico JavaFX sigue pendiente.

## Apertura de caja con desglose persistente — 2026-11-29

- Apertura obligatoria con identidad real, fecha/hora, importes rápidos que no confirman, observaciones y conteo opcional. Los detalles de denominación se guardan inmutables en la misma transacción que la sesión, movimiento y auditoría.
- Migración aditiva a esquema 10. Pruebas cubren validación, persistencia, inmutabilidad e interrupción transaccional.
- Verificación de apertura: `mvn clean test` — BUILD SUCCESS, 91 pruebas, 0 fallas/errores; QA visual aún pendiente por falta de escritorio accesible.

## Apertura de caja y desglose de fondo — 2026-11-29

- El diálogo obligatorio de apertura identifica cajero autenticado, caja lógica `CAJA-1`, nuevo turno y fecha/hora viva; ofrece botones $500, $1,000, $1,500 y $2,000 que solo rellenan el importe.
- El desglose opcional se valida contra el fondo declarado y el catálogo de denominaciones en `CashService`, y se persiste con una migración aditiva a esquema 10 en `cash_opening_count_detail`. Los detalles son inmutables y la apertura, fondo/movimiento, auditoría y desglose confirman o revierten en una sola transacción.
- Se agregaron pruebas de esquema/idempotencia, coincidencia de total, persistencia, inmutabilidad y rollback por fallo de auditoría.
- Verificación: `mvn clean test` — BUILD SUCCESS, 91 pruebas, 0 fallas/errores. QA visual/operativo del diálogo en escritorio JavaFX sigue pendiente.

## Búsqueda de producto con teclado — 2026-11-29

- El diálogo de búsqueda presenta catálogo real en tabla con código, producto, existencia y precio, conserva filtro de categoría y búsqueda dinámica parametrizada del DAO existente.
- Flechas ↑/↓ permiten moverse por los resultados, Enter agrega el seleccionado, doble clic/botón agrega, y Esc cierra. Resultados agotados quedan deshabilitados y el controlador impide agregarlos.
- El campo de escaneo ahora reconoce coincidencia exacta por código de barras o SKU; se mantiene el incremento de unidades y validación de stock del carrito.
- Verificación: `mvn clean test` — BUILD SUCCESS, 88 pruebas, 0 fallas/errores. El entorno no permite probar interacción gráfica real; QA visual y de teclado con JavaFX queda pendiente.

## Diseño de la pantalla POS — 2026-11-29

- Se reorganizó el módulo en dos zonas: carrito/escáner y panel de búsqueda, resumen de importes y cobro; se aplicó el verde, encabezado con marca POS y fecha/reloj actualizados cada segundo.
- La cabecera muestra al cajero autenticado y los datos reales del turno (caja, folio, hora de apertura y efectivo esperado). Se conservó la validación de turno en caja antes de cobrar.
- F2 abre el catálogo de búsqueda y F12 inicia/confirma el flujo de cobro en efectivo; siguen disponibles F6–F9 para acciones de caja. Se añadió “Opciones Gerenciales” con acceso al control de caja y al catálogo existente, que conserva sus verificaciones de permiso.
- Verificación: `mvn clean test` — BUILD SUCCESS, 88 pruebas, 0 fallas/errores; XML FXML, bindings y literales monetarios verificados por pruebas. QA visual de la ventana JavaFX aún no disponible en este entorno.
- Alcance: esta iteración implementa el diseño de la pantalla principal. Cobro con tarjeta/mixto y selección de producto por flechas pertenecen a las etapas posteriores del brief y no se simulan aquí.

## Acciones de caja desde el POS — 2026-11-29

- Se añadió menú de Acciones de caja con consulta de movimientos, entrada, retiro, corte X y cierre Z. F6–F9 ejecutan entrada, retiro, X y Z; los atajos no disparan mientras se escribe.
- Entradas y retiros persisten por `CashService`; retiros requieren reautenticación ADMIN y evento auditado. El corte X persiste snapshot sin cerrar el turno.
- El arqueo/corte Z recalcula efectivo contado/diferencia en vivo, requiere motivo para cualquier descuadre, confirma el cierre, bloquea si hay una venta pendiente y deshabilita cobros al cerrar.
- Verificación: `mvn clean test` — BUILD SUCCESS, 88 pruebas, 0 fallas/errores; FXML y handlers estructurales pasan. QA visual aún pendiente por falta de escritorio accesible.

## Autorizaciones del carrito POS — 2026-11-29

- Disminuir cantidad, quitar producto, cancelar una venta con contenido y aumentar un descuento solicitan usuario y contraseña de una cuenta ADMIN activa; el solicitante no puede aprobar su propia operación.
- Cada permiso se valida contra `AuthenticationService`, y el cambio del carrito sucede solo tras autenticar correctamente.
- `PosAuthorizationService` persiste evento inmutable en `cash_audit` dentro del turno propio, con solicitante, aprobador, acción, producto/cantidades y motivo. La contraseña se limpia y nunca se guarda.
- Verificación: `mvn clean test` — BUILD SUCCESS, 88 pruebas, 0 fallas/errores; nuevas pruebas verifican ADMIN autorizado, cajero, credenciales incorrectas, autoautorización, auditoría y su inmutabilidad. `git diff --check` pendiente de revisión final.

## Ergonomía principal del POS — 2026-11-29

- El FXML principal centra la venta en el carrito, escáner y cobro; el catálogo dejó de estar permanentemente visible.
- `Buscar producto`/F2 abre el catálogo modal; la primera iteración usaba tarjetas, y el rediseño del 2026-11-29 lo sustituyó por tabla seleccionable con navegación de teclado.
- La barra operativa muestra cajero, turno/caja/efectivo esperado, estado de apertura, hora y fecha. El reloj JavaFX actualiza cada segundo y se detiene al retirar la vista.
- Atajos actuales: F2 búsqueda, F12 cobro, F6–F9 operaciones de caja, Supr quitar (cuando el carrito tiene foco), Esc cancelar (fuera de campos de texto).
- Verificación: `mvn clean test` — BUILD SUCCESS, 86 pruebas, 0 fallas/errores; incluye estructura y bindings FXML. La carga interactiva y QA visual JavaFX siguen pendientes por falta de escritorio accesible.

## Flujo obligatorio de turno al iniciar sesión — 2026-11-29

- El layout valida el turno de `CAJA-1` abierto por el usuario autenticado. Si existe, continúa al módulo inicial permitido; si no, abre Control de caja y presenta automáticamente el diálogo de apertura.
- Cancelar la apertura cierra la sesión y regresa al login. Si la caja está abierta por otra cuenta, informa al usuario y vuelve al login en vez de compartir el turno.
- El checkout valida dentro de la transacción que el turno corresponda al cajero autenticado. El POS informa y bloquea el cobro cuando no existe turno propio.
- Verificación: `mvn clean test` — BUILD SUCCESS, 86 pruebas, 0 fallas/errores; incluye prueba de venta con sesión ajena. `FxmlResourcesTest` verifica los enlaces estructurales; no se pudo hacer QA visual JavaFX sin escritorio accesible.

## Etapa 10B — Persistencia base de control de caja — 2026-11-27

- Se migró de forma aditiva el esquema SQLite a versión 7. Se agregaron `cash_session`, `cash_movement`, `cash_audit`, `cash_x_report` y `cash_z_report`, restricciones, índices e inmutabilidad para movimientos y auditoría.
- `CashSession`, `CashMovement` y `CashMovementType` definen el modelo inicial; `CashDao`/`SqliteCashDao` y `CashService` permiten abrir turno con fondo inicial (incluido cero), consultar turno abierto, registrar entradas/retiros/gastos y consultar movimientos. Apertura y movimientos más su auditoría comparten transacción.
- Se agregaron permisos independientes de caja. `CAJERO` puede operar/cerrar su turno y consultar estado/corte X; el historial completo queda administrativo.
- Verificación: `mvn -q -DskipTests package` completó; `mvn -q test` completó con la suite total sin fallas. Las pruebas nuevas cubren inicialización versión 7, apertura, duplicado, movimiento persistente, auditoría e inmutabilidad.
- Límite de esta subetapa: no hay todavía UI, saldo/cálculo, integración transaccional con ventas/devoluciones, corte X generado ni cierre/arqueo Z. La venta actual sigue sin requerir turno abierto hasta completar 10C.

## Etapa 10C — Integración transaccional con ventas y devoluciones — 2026-11-27

- La migración añade `sale.cash_session_id` y `sale_return.refund_method`; las devoluciones existentes quedan como `UNKNOWN`, sin atribuirlas a efectivo.
- Una venta nueva requiere turno abierto. El DAO asocia la venta al turno y registra `SALE` por el total neto cobrado más la auditoría, en la misma transacción que la venta, el pago y el inventario. Reintentos idempotentes devuelven la venta existente sin crear otro movimiento.
- Las devoluciones solicitan método (`CASH`, `CARD` o `TRANSFER`). Un reembolso en efectivo requiere turno abierto y fondos disponibles, crea un `REFUND` más auditoría dentro de la misma transacción de devolución e inventario; tarjeta/transferencia no cambia el efectivo físico. Las dos pantallas existentes incluyen selector de método.
- Verificación: `mvn -q -DskipTests package` y `mvn -q test` completaron sin fallas; pruebas de integración verifican rollback de venta/devolución, ingreso único, reembolso efectivo, devolución no monetaria en caja y método histórico desconocido mediante la migración.
- En esta subetapa todavía no existía pago mixto; quedó implementado en la ampliación del 2026-11-29 registrada al inicio de este documento. No había UI de control de turnos, cortes X/Z ni arqueo.

## Etapa 10D — Estado y movimientos de caja — 2026-11-27

- Se agregó la vista `cash.fxml` y `CashController`, conectados al sidebar para ADMIN y CAJERO. Presenta turno/folio, cajero de apertura, hora, fondo, ventas en efectivo, entradas, retiros, gastos, devoluciones, efectivo esperado y lista de movimientos recientes.
- La pantalla permite abrir caja con fondo inicial (incluido cero), registrar entradas, retiros y gastos. Los gastos distinguen pago en efectivo de registro sin salida física; retiros y gastos pagados en efectivo se rechazan si exceden el disponible.
- `CashService.snapshot()` calcula el esperado desde movimientos persistidos; no usa saldos simulados. Se amplió la validación estructural FXML para la nueva vista y sus bindings.
- Verificación: `mvn -q test` completó sin fallas y `git diff --check` no reportó errores. La revisión gráfica real JavaFX sigue pendiente por falta de sesión de escritorio accesible.
- Pendiente: cortes X/Z e historial de cortes.

## Etapa 10E — Corte X — 2026-11-27

- `CashService.cutX()` toma estado del turno y resumen de ventas agrupado por forma de pago/descuentos, genera folio `CX-*` y persiste snapshot JSON con los valores y movimientos observados. Guarda auditoría de la consulta.
- La interfaz permite consultar el corte X; repetirlo crea folios independientes y no altera el saldo ni el estado `OPEN`.
- Verificación: `CashServiceIntegrationTest` comprueba múltiples cortes, snapshot esperado y acumulados intactos. `mvn -q test` completó sin fallas; `git diff --check` está limpio.

## Etapa 10F — Arqueo y corte Z — 2026-11-27

- El inicializador pasa a versión 8 y crea `cash_count_detail` con valor, cantidad y subtotal por denominación. La lista de billetes/monedas está centralizada en `CashService` y puede extenderse.
- La pantalla captura cantidades, calcula el total contado, exige observaciones si hay diferencia y solicita confirmación explícita. El DAO vuelve a comprobar turno abierto, esperado y número de movimientos; una caja cambiada durante el arqueo se rechaza para repetir el conteo.
- El cierre persiste conteo, esperado, diferencia, snapshot Z, detalle de denominaciones y auditoría en una transacción; cambia el turno a `CLOSED`. El índice único de turno abierto y validaciones de servicio/DAO impiden nuevas operaciones y cierres repetidos.
- Verificación: pruebas de arqueo exacto, diferencia documentada, persistencia de 12 denominaciones, cierre, rechazo posterior, migración versión 8 y suite completa `mvn -q test` sin fallas.

## Etapa 10G — Historial y salidas imprimibles — 2026-11-27

- Se habilitó el historial de cortes X/Z con detalle histórico de snapshots y arqueo. CAJERO consulta sus propios cortes; ADMIN puede consultar todos los usuarios.
- Desde el detalle se puede exportar HTML local con formato de impresión o enviar a `PrinterJob` de JavaFX. El comportamiento no depende del renderizador JasperReports existente.
- Verificación de integración general: recursos FXML/bindings, suite completa y persistencia SQLite de sesiones/cortes. La impresión física depende de una impresora disponible; no hay QA visual JavaFX real en esta sesión.

## Etapa 10H — Integridad y pruebas finales de caja — 2026-11-27

- Se añadieron triggers SQLite para impedir cambios/borrado de turnos cerrados, cortes X/Z y conteos por denominación; las consultas de turnos históricos verifican alcance propio o administrativo.
- La suite cubre apertura/duplicado, movimientos y fondos disponibles, venta/refund asociados y rollback, X repetible, arqueo, diferencia, cierre, fallos transaccionales, persistencia y permisos.
- Verificación final automatizada: `mvn -q test` completó; `CashServiceIntegrationTest` reportó 6 pruebas, 0 fallas/errores; `git diff --check` limpio. La carga visual JavaFX y dispositivos de impresión no se pudieron comprobar en este entorno.
- El refinamiento de requisitos agregó categoría y referencia opcional a gastos, conteos de operación explícitos en snapshots, protecciones SQLite contra operaciones tardías en turnos cerrados y migración aditiva a esquema versión 9. La suite final `mvn -q clean package` reportó 8 pruebas de caja, 0 fallas/errores.

## Estado inicial — 2026-11-24

- El directorio de trabajo `/home/juangs/Projects/BienestarPOS` no contiene código fuente, `pom.xml`, README ni estructura de aplicación visible.
- El directorio `.git` existe, pero está vacío; `git status` no reconoce el directorio como repositorio Git válido.
- No se encontraron archivos `AGENTS.md` en los proyectos inspeccionados bajo `/home/juangs/Projects`.
- Se creó `AGENTS.md` y la documentación de control solicitada (`PLAN.md`, `PROGRESS.md`, `DECISIONS.md`, `ARCHITECTURE.md`).
- No se compilaron ni ejecutaron pruebas porque no hay proyecto Maven o código que compilar en esta ubicación.
- No hay funcionalidad de aplicación implementada o verificada en este checkout.

## Etapa 1 — Fundamentos del POS — 2026-11-24

- Proyecto Maven configurado para compilar con release 21, JavaFX 21, FXML, SQLite JDBC y JUnit 5. El entorno tiene OpenJDK 25.0.5 y Maven 3.9.11.
- No se encontraron clases de conexión del profesor. Se implementó un proveedor provisional aislado en `config/DatabaseConfig` y `config/DatabaseConnection`.
- SQLite se inicializa en `data/bienestarpos.db` (configurable por propiedad JVM) con tablas `app_user` y `app_setting`, claves foráneas activadas y `quick_check`.
- Se implementó login con hash PBKDF2, layout principal con sidebar/navegación, manejo visible de excepciones y CSS centralizado.
- Se creó README con comandos `mvn test` y `mvn javafx:run`.
- Verificación: `mvn test` — BUILD SUCCESS; 3 pruebas ejecutadas, 0 fallas/errores. Cubren creación de esquema/conexión, verificación del hash, XML de FXML y presencia de CSS.
- No se pudo validar el arranque visual de JavaFX ni cargar controles con `FXMLLoader`: aunque existe variable `DISPLAY=:0`, GTK reporta `Unable to open DISPLAY` y no está disponible `xvfb-run`. La validación FXML automatizada es estructural, no una carga del toolkit.
- La aplicación no crea usuario demo ni tiene todavía flujo de alta/inicialización de usuario; por ello el login no puede completarse hasta que se incorpore una cuenta por un mecanismo seguro en etapa posterior.
- `.git` estaba vacío y el directorio no era reconocido como repositorio válido; se dejó pendiente inicializar Git dentro del workspace (no se importó historial externo).

## Etapa 2 — Diseño UX/UI y Dashboard — 2026-11-24

- Se rediseñó el layout principal con sidebar oscuro, encabezado contextual, perfil/sesión visual, estado local, navegación resaltada y estilo centralizado con la paleta azul/gris solicitada.
- La navegación presenta Dashboard, Punto de venta, Productos, Categorías, Inventario, Ventas, Devoluciones, Reportes, Análisis inteligente, Usuarios y Configuración. Cada opción funciona; los módulos no implementados abren un estado claramente marcado como pendiente.
- Se creó `dashboard.fxml` con tarjetas para ventas del día, número de ventas, productos, bajo stock y agotados; gráfico de ventas; tabla de productos más vendidos; ventas recientes y alertas.
- El dashboard utiliza `DashboardService` y `DashboardSnapshot`; hoy devuelve valores no disponibles y listas vacías porque todavía no existen tablas de ventas/productos. No se muestran cifras ficticias.
- Verificación: `mvn test` — BUILD SUCCESS; 4 pruebas, 0 fallas/errores. Incluye esquema SQLite, hash, estructura XML y coherencia estática de IDs/manejadores de controladores, más estado vacío del dashboard.
- Límite visual: no se pudo abrir/cargar JavaFX en una ventana real debido al display inaccesible documentado en etapa 1; las vistas y recursos pasan verificación estructural, pero queda pendiente QA visual en escritorio.
- Se mantiene el login/logout de etapa 1; no hay POS, devoluciones, catálogo, reportes ni analítica implementados.

## Etapa 3 — Gestión de productos — 2026-11-24

- Se añadieron tablas SQLite `category`, `subcategory` y `product`, índices para búsqueda, unicidad de códigos/nombres, restricciones numéricas y clave foránea compuesta para asegurar que subcategoría y categoría coincidan.
- Se implementaron modelos `Product`, `Category`, `Subcategory`, interfaz `ProductDao`, implementación JDBC `SqliteProductDao` y `ProductService` con validaciones.
- El DAO ofrece consultas parametrizadas para nombre, código interno y barcode; filtro por categoría; orden seguro por columnas permitidas; detalles; alta/edición; baja lógica. Categoría y subcategorías se administran con validación de duplicados y bajas lógicas; la baja de categoría desactiva sus subcategorías y productos relacionados.
- Se conectó Productos del sidebar al catálogo FXML con tabla, búsqueda con debounce, filtro, orden, formularios, detalles, confirmación de baja y diálogo de gestión de categorías/subcategorías.
- Imágenes: se seleccionan formatos PNG/JPG/GIF/WEBP hasta 8 MB, se verifica firma, se previsualizan y guardan con UUID bajo `data/images/products`; se usa imagen PNG predeterminada si falta una.
- Verificación: `mvn test` — BUILD SUCCESS; 11 pruebas, 0 fallas/errores. Pruebas de integración JDBC en DB temporal cubren CRUD, búsqueda, unicidad, categorías/subcategorías, baja lógica, validación y almacenamiento de imágenes.
- Pendiente: QA visual real de FXML/diálogos porque el entorno gráfico continúa sin display accesible. No se implementaron POS, devoluciones, reportes, inventario como módulo ni analítica.

## Etapa 4 — Gestión de inventario — 2026-11-24

- Se añadió `inventory_movement` con tipo, producto, cantidad, saldo anterior/posterior, fecha, usuario, motivo y referencia; el esquema llegó a versión 3.
- Se implementaron tipos Entrada, Salida, Ajuste positivo, Ajuste negativo, Venta y Devolución. Los dos últimos quedan disponibles para integración posterior; la UI de esta etapa registra entradas/salidas/ajustes.
- `InventoryService` valida cantidades positivas, precisión, motivo, referencia y usuario. `SqliteInventoryDao` actualiza stock e inserta el movimiento en la misma transacción JDBC con comparación del saldo anterior; no permite saldo negativo. Triggers bloquean UPDATE/DELETE del historial.
- El catálogo ya no permite modificar stock directamente: nuevos productos inician en cero y cambios de existencias deben quedar registrados desde Inventario.
- Se conectó Inventario del sidebar con dashboard de existencias, conteos de disponibles/bajo stock/agotados, búsqueda, filtro de estado, tabla de stock, formularios de movimientos, filtros de historial y detalle.
- El login ahora conserva `CurrentSession`. Para bases sin usuarios, la primera ejecución ofrece crear el administrador inicial con hash PBKDF2; no existen credenciales predeterminadas. Cada movimiento valida y guarda un usuario activo.
- Verificación: `mvn package` — BUILD SUCCESS; 17 pruebas, 0 fallas/errores. Incluye entradas/salidas/ajustes, saldo anterior/posterior, sesión y usuario, rechazo de saldo negativo, filtros, triggers inmutables, alta de administrador, CRUD del catálogo e imágenes.
- Pendiente: prueba visual de ventanas JavaFX debido a que el display del entorno no es accesible. POS y devoluciones aún no llaman los tipos de movimiento correspondientes; no se implementaron en esta etapa.

## Etapa 5 — Punto de venta — 2026-11-24

- Se añadió esquema versión 4 con ventas, renglones y pagos; claves únicas de folio/idempotencia, restricciones e inmutabilidad de registros.
- POS conectado a productos reales: búsqueda por nombre/código/barcode, captura de lector USB tipo teclado, adición incremental al carrito y manejo de líneas únicas.
- Carrito permite modificar cantidades, aplicar descuentos porcentuales y retirar productos; cálculos monetarios con `BigDecimal` y redondeo a dos decimales.
- Checkout inicial solo en efectivo: requiere pago suficiente y calcula cambio. La interfaz bloquea doble envío; la clave idempotente también protege la persistencia de reintentos.
- `SqliteSaleDao` valida producto/cajero/stock en transacción y confirma venta, detalle, pago, actualización de inventario y movimiento `SALE` en conjunto; el rollback se cubrió con fallo inducido en prueba.
- Ticket con vista previa y exportación HTML local de 80 mm, escapado de contenido y estilos listos para imprimir desde un navegador.
- Atajos: F2 búsqueda, F4 cobro, Escape cancelar/cerrar según contexto, Delete eliminar selección. Política de impuesto inicial: no se agrega ni desglosa; el precio de catálogo es el importe comercial, guardado como `tax_mode=NONE`, sin afirmar obligaciones fiscales.
- Verificación: `mvn package` — BUILD SUCCESS; 24 pruebas ejecutadas, 0 fallas/errores. `git diff --check` sin errores. Incluye prueba de exportación/escape de ticket.
- Pendiente: QA visual y carga de controles JavaFX en escritorio por limitación de display del entorno. La impresión física también depende del navegador/impresora del usuario.

## Etapa 6 — Historial y devoluciones — 2026-11-24

- Se actualizó el esquema a versión 5 y se añadieron `sale_return` y `sale_return_line`, con relación a venta original, renglón vendido, usuario, fecha, motivo, disposición y monto devuelto. Triggers bloquean UPDATE/DELETE.
- Historial JDBC con búsqueda por folio/cajero, intervalo de fechas y forma de pago; consulta detalle con artículos, cantidades, importe, pago y ticket exportable para reimpresión.
- La navegación Ventas y Devoluciones abre la vista de historial. Desde una venta se consultan tickets y devoluciones anteriores o se inicia una devolución.
- `ReturnService` valida sesión, motivo y productos únicos. `SqliteReturnDao` valida venta completada, pertenencia del renglón, cantidades positivas y saldo pendiente; calcula reembolsos y conserva folio de la venta.
- Devolución atómica: cabecera, renglones y total se insertan juntos; para `RESTOCK` se incrementa stock y se crea movimiento `RETURN` atribuido al usuario. `DISCARD` mantiene cantidad/condición/motivo auditados en el comprobante sin incrementar stock.
- Se añadió confirmación explícita, consulta del historial de devoluciones y comprobante con vista previa/exportación HTML imprimible. El historial permite reimprimir ticket mediante `PrinterJob` o exportar HTML.
- Verificación: `mvn test` — BUILD SUCCESS; 29 pruebas, 0 fallas/errores. Incluye búsqueda por filtros, parcial y total, saldo pendiente, descarte sin reintegro, rollback por error de movimiento y exportación/escape de comprobante. `git diff --check` sin errores.
- Pendiente: QA visual y carga de controles JavaFX en escritorio por limitación de display; impresión física depende de navegador/impresora.

## Etapa 7 — JasperReports — 2026-11-24

- Se incorporaron JasperReports 7.1.1 y el módulo PDF en Maven. Las plantillas usan el nuevo formato JRXML 7 y están separadas por cuatro grupos: inventario, ventas, devoluciones y resumen ejecutivo.
- Se implementaron 13 pares JRXML/SQL iniciales: inventario general, por categoría y subcategoría, bajo stock; ventas diarias, por periodo y categoría, más vendidos; devoluciones por periodo y productos devueltos; ingresos por periodo, comparativo mensual y estadísticas generales.
- Las consultas ejecutan sobre SQLite real desde `SqliteReportDao` con `PreparedStatement` y filtros enlazados; el SQL vive en recursos por separado para mantener los controladores y los JRXML sin lógica JDBC.
- El selector de reportes carga filtros de fecha, categoría, subcategoría y usuario desde la base. Top productos acepta límite; las fechas pueden delimitar uno o ambos extremos.
- `ReportService` valida filtros, compila/cachea cada JRXML, rellena desde filas JDBC y exporta PDF. `ReportPreviewRenderer` convierte páginas mediante Jasper `Graphics2D` a PNG para vista previa JavaFX; no se utiliza Swing.
- Los informes presentan marca tipográfica B, título, periodo, fecha/hora, encabezados, totales cuando corresponden, pie y página. Sin resultados se muestra un estado vacío Jasper, nunca filas ficticias.
- Las agrupaciones de ventas por categoría usan la categoría actual de cada producto: las ventas antiguas no guardan snapshot de categoría/subcategoría.
- Verificación: `mvn package` — BUILD SUCCESS; 33 pruebas ejecutadas, 0 fallas/errores (incluye compilación y llenado de los 13 JRXML, consultas con filtro, renderizado PNG y exportación PDF); `git diff --check` sin errores.
- Pendiente: QA visual de módulo/diálogo en escritorio con display accesible. La vista previa de página se verifica por renderizado PNG en pruebas headless, no en una ventana real.

## Ampliación del módulo de reportes — 2026-11-26

- Se corrigió el resumen diario para agrupar por fecha e incluir operaciones, promedio y unidades; ventas por categoría ahora incluye participación porcentual.
- Se añadieron resúmenes reales por cajero y método de pago con número de ventas, total, promedio y unidades, y un detalle de devolución por folio, venta original, fecha, usuario, producto, motivo, disposición y monto. Los métodos se traducen desde los valores almacenados (`CASH`, `CARD`, `TRANSFER`).
- Los filtros por producto y método de pago se enlazaron como parámetros en las consultas pertinentes; el método se desactiva para informes de inventario. Se añadió limpieza de filtros.
- La vista previa agrega gráficas JavaFX basadas en filas SQL reales para ventas diarias, categoría, productos más vendidos, cajeros y métodos de pago.
- La marca de los PDF toma el nombre del negocio desde `app_setting` y usa una etiqueta de BienestarPOS cuando todavía no hay un nombre configurado.
- Se corrigió la observabilidad del error genérico: DAO/servicio/controlador registran el stack trace y el contexto de SQL, plantilla, filtros, parámetros, fila y exportación. Se confirmó que no hay recursos `.jasper` que puedan quedar obsoletos: los JRXML se compilan desde el classpath a caché en memoria.
- Se añadió exportación CSV UTF-8 con BOM, encabezados, escape de caracteres especiales y selección de destino. PDF conserva Jasper paginado. La impresión se realiza desde un lector PDF; no hay integración con impresora física ni exportación Excel nativa.
- Se creó `docs/reportes.md` con consultas, cálculos, filtros, exportaciones, límites y pruebas. Se documenta que no hay costo histórico por línea, de modo que no se presenta utilidad; inventario a precio de venta se distingue de costo.
- Verificación final: `mvn clean test` — BUILD SUCCESS; 73 pruebas, 0 fallas/errores/omitidas. Incluye 16 definiciones SQL/Jasper (con plantillas compartidas), consultas integradas con SQLite temporal, agregaciones por cajero/pago/día, participación, filtros de producto/método, CSV, PDF, resultados vacíos y nombre configurado del negocio. Una comprobación Java adicional en solo lectura contra la base local generó los 16 reportes en Jasper, PDF y CSV; Inventario general retornó 400 filas y 24 páginas. `FxmlResourcesTest` verifica estructura/bindings del FXML; no es carga interactiva JavaFX.
- Límite diagnóstico: el mensaje genérico reportado por el usuario no se reprodujo contra la base actual, así que no atribuyo ese evento a una columna o parámetro específico. Los logs incorporados sí expondrán la causa si persiste en otra instalación.

## Etapa 8 — Análisis inteligente — 2026-11-24

- Se conectó el destino Análisis inteligente al panel FXML con filtros de periodo, indicadores de ventas/devoluciones/neto/operaciones/alertas, gráfica diaria, resumen textual y tabla de rotación/reabastecimiento.
- `SqliteAnalyticsDao` consulta ventas completadas, devoluciones registradas, productos activos, stock, mínimo y unidades históricas vendidas en SQLite mediante JDBC y fechas parametrizadas; no fabrica datos ni requiere API externa.
- `AnalyticsService` calcula promedio diario solo con intervalo completo, cobertura (`stock / promedio diario`) y sugerencia (`ceil(max(stock mínimo, promedio diario × 14 días) - existencia)`). Sin intervalo completo usa solamente el mínimo configurado y declara la base limitada. Agotado y mínimo/bajo stock se priorizan en la tabla.
- La interfaz explica que la sugerencia es una referencia estadística y no contempla proveedor, empaque, caducidad o estacionalidad. Venta neta se muestra como ventas brutas menos devoluciones, sin llamarla utilidad.
- Verificación original de etapa: `mvn package` — BUILD SUCCESS; 37 pruebas, 0 fallas/errores. En auditoría posterior se corrigió el mapeo JavaFX de records a propiedades JavaBean para las tablas analíticas y del dashboard, se robusteció el reporte de errores de navegación y se quitaron declaraciones CSS no compatibles.
- Verificación de auditoría: `mvn clean test` — BUILD SUCCESS; 38 pruebas, 0 fallas/errores. `git diff --check` sin errores. QA gráfico sigue pendiente por falta de display accesible.
- Pendiente: integración con proveedores externos (opcional y no necesaria para el análisis); QA visual con ventana JavaFX en display accesible.

## Etapas

| Etapa | Estado | Evidencia / limitaciones |
|---|---|---|
| Base documental y contexto | Completada | Archivos de instrucciones y documentación creados; inspección de archivos realizada. |
| Etapa 1: fundamentos JavaFX/Maven/JDBC/SQLite | Implementada; prueba visual pendiente | Compila y pasan pruebas. El alta segura inicial de administrador se añadió en etapa 4; QA de ventana pendiente por display no accesible. |
| Etapa 2: UX/UI y Dashboard | Implementada; QA visual pendiente | Navegación y estados pendientes conectados; datos vacíos hasta etapas de persistencia; `mvn test` pasa con 4 pruebas. |
| Etapa 3: Gestión de productos | Implementada; QA visual pendiente | Persistencia, CRUD, búsqueda, categorías/subcategorías e imágenes probadas; 11 pruebas pasan. |
| Etapa 4: Gestión de inventario | Implementada; QA visual pendiente | Transacciones, usuario responsable, reglas de saldo, historial, filtros y alertas cubiertos por pruebas; 17 pruebas pasan. |
| Etapa 5: Punto de venta | Implementada; QA visual pendiente | Checkout transaccional, stock/movimiento, idempotencia, carrito y ticket cubiertos por pruebas; exportación HTML imprimible. |
| Etapa 6: Historial y devoluciones | Implementada; QA visual pendiente | Filtros, detalle/ticket, devolución parcial/total, saldo, disposición de stock, auditoría y rollback cubiertos por pruebas. |
| Etapa 7: JasperReports | Implementada; QA visual pendiente | 16 definiciones Jasper, consultas SQLite, gráficas reales, PDF/CSV, filtros y agregaciones probadas; QA interactiva requiere display. |
| Etapa 8: Análisis inteligente | Implementada; QA visual pendiente | Análisis local determinista de ventas/inventario, cobertura, recomendaciones, alertas y tendencia; 37 pruebas pasan. No requiere API externa. |
| Etapa 9A: Catálogo de datos | Implementada; verificación automatizada | Seed transaccional e idempotente de 20 categorías, 40 subcategorías y 400 productos con precios de referencia MXN; conserva filas existentes. |
| Etapa 9B: Imágenes de catálogo | Implementada; QA visual pendiente | 20 PNG locales, compartidos por categoría; los 400 productos CAT9A reciben rutas relativas. Respaldo local para rutas inválidas. |
| Etapa 9C: Pruebas unitarias e integración | Implementada; JavaFX gráfico pendiente | 17 unitarias y 31 de integración SQLite/Jasper; `mvn clean package` — 48 pruebas, 0 fallas/errores. |
| Etapa 9D: Documentación académica y requisitos | Implementada; levantamiento del negocio pendiente | Paquete documental con RF/RNF trazados al código, arquitectura, datos, calidad, validación y plantillas sin datos inventados. No es certificación ISO. |
| Etapa 9E: Diagramas UML | Implementada; renderizado visual externo disponible | 17 diagramas Mermaid (casos, clases, arquitectura, 6 actividades y 7 secuencias) organizados por tipo y trazados a código. |

## Etapa 9A — Catálogo de datos — 2026-11-25

- `Main.start` ejecuta `CatalogSeed` después de inicializar la base SQLite existente; no agrega tablas ni altera DAOs y mantiene las fixtures de prueba aisladas. Inserta 20 categorías especificadas, dos subcategorías por categoría y 20 artículos por categoría (400 en total) dentro de una transacción.
- Los productos tienen códigos estables `CAT9A-CC-PP`, código de barras numérico único de 13 dígitos, unidad, existencias, mínimo, precio de compra y precio de venta de referencia en MXN. Los nombres se componen de artículos comerciales plausibles y presentaciones; frutas/verduras usan selección A/B por kg.
- En la implementación inicial de 9A, `ON CONFLICT DO NOTHING` evitaba duplicados y no asignaba imágenes; 9B extendió el conflicto para completar solo rutas de imagen vacías, preservando las rutas ya configuradas.
- Reejecución: inicia BienestarPOS usando la misma ruta de base (`bienestarpos.db.path`); el seed corre al inicio de la aplicación y se revierte completo ante error.
- Verificación: `mvn clean package` — BUILD SUCCESS; 42 pruebas, 0 fallas/errores. `DatabaseInitializerTest` ejecuta dos veces el seed en SQLite temporal y comprueba 20 categorías, al menos 2 subcategorías y 20 productos por categoría, 400 productos, relaciones compatibles, precios/stock válidos y códigos únicos.

## Etapa 9B — Imágenes locales — 2026-11-26

- `CatalogSeed` genera de forma determinista 20 ilustraciones PNG locales, una por cada categoría, en `data/images/catalog/`; cada producto del seed apunta mediante una ruta relativa al recurso compartido de su categoría. Son ilustraciones genéricas compartidas, no 400 fotografías únicas. El arranque repite la generación y repara/actualiza imágenes ausentes sin sobrescribir rutas de imagen ya configuradas para productos existentes.
- Las imágenes residen bajo la carpeta configurable `bienestarpos.data.dir`; no dependen de URLs, recursos descargados ni rutas absolutas persistidas. El selector existente conserva su almacenamiento local de imágenes elegidas por usuario en `data/images/products/`.
- En la vista de detalle/edición de productos, las rutas se resuelven bajo la carpeta de datos, se rechazan rutas absolutas o que escapen de ella y se comprueba que el archivo exista y sea decodificable por JavaFX. Ante una ruta inválida, archivo ausente o recurso de respaldo ausente, se usa la imagen placeholder local o una imagen JavaFX mínima. El POS no representa imágenes actualmente y no depende de ellas para vender.
- Verificación automatizada: `DatabaseInitializerTest` ejecuta dos veces el seed contra SQLite temporal, comprueba 20 categorías, al menos 40 subcategorías, 400 productos activos, asociaciones y rutas, 20 rutas únicas, integridad de categorías/precios/existencias/códigos y decodificación de los 20 PNG. `FxmlResourcesTest` comprueba la disponibilidad de la imagen placeholder del classpath.
- QA visual de ventanas JavaFX no ejecutado en este entorno sin display gráfico. La decodificación de cada PNG se verificó con `ImageIO`. Se intentó construir `javafx.scene.image.Image` desde JUnit, pero JavaFX no pudo inicializar su pipeline gráfico/toolkit en este entorno (además de no poder escribir su caché nativa bajo `~/.openjfx`); por eso la carga JavaFX queda pendiente de una sesión de escritorio. En la aplicación, la vista usa carga síncrona y comprueba `Image.isError()` para activar el respaldo.

## Etapa 9C — Pruebas unitarias e integración — 2026-11-26

- Se añadieron etiquetas JUnit `unit` e `integration`, más los perfiles Maven `unit-tests` e `integration-tests`; `mvn test` ejecuta ambas suites. Ejecutar por separado con `mvn -Punit-tests test` y `mvn -Pintegration-tests test`.
- 17 pruebas unitarias cubren carrito, límites de stock/descuento, cálculo con `BigDecimal` y redondeo, efectivo exacto/cambio/rechazo de importes inválidos, hash de contraseñas, almacenamiento de imágenes, exportadores y estructura de recursos FXML/CSS.
- 31 pruebas de integración usan SQLite temporal creado por `@TempDir`; validan productos/categorías/subcategorías y sus validaciones, acceso directo al DAO/JDBC, persistencia y búsqueda parametrizada, movimientos de inventario, checkout/idempotencia/rollback, devoluciones/saldos/rollback, los reportes Jasper iniciales con SQL real/filtros/PDF/PNG y análisis desde ventas/devoluciones/existencias reales. Ninguna prueba abre ni modifica `data/bienestarpos.db` del usuario.
- Verificación: `mvn -Punit-tests test` — 17 aprobadas; `mvn -Pintegration-tests test` — 31 aprobadas; `mvn clean package` — BUILD SUCCESS, 48 pruebas, 0 fallas/errores/omisiones; `git diff --check` sin errores.
- Un primer intento de la prueba directa del DAO falló por comparar escala de `BigDecimal` (`10` contra `10.00`), no por el resultado almacenado. La expectativa se corrigió para comparar valor numérico y la prueba pasó. No se reprodujeron fallos de producción que requirieran cambios al código de aplicación.
- No se ejecutó carga visual ni `FXMLLoader` con toolkit real: el entorno carece de display/pipeline JavaFX disponible. La prueba FXML existente es estructural; no reemplaza QA gráfico en escritorio.

## Etapa 9D — Documentación académica y requisitos — 2026-11-26

- Se creó `docs/documentacion_academica/` con índice, contexto/requisitos, arquitectura/datos/seguridad, interfaces/calidad, validación/pruebas/limitaciones y formato vacío de levantamiento de negocio.
- Los RF y RNF tienen ID, descripción, prioridad, criterios de aceptación verificables y estado actual. Se identifican explícitamente capacidades parciales o pendientes (p. ej. Dashboard con estado vacío, autorización por rol, backup/restore, QA visual y medición de rendimiento); no se presentan como implementadas.
- La estructura de especificación toma como referencia ISO/IEC/IEEE 29148:2018. La relación de calidad describe el modelo ISO/IEC 25010:2023; se documenta que la referencia no es una certificación ni auditoría de conformidad.
- El negocio se describe solo como tipo de establecimiento objetivo indicado en los requisitos. No hay entrevistas u observaciones realizadas; se incluyó plantilla para recolectarlas con consentimiento y diferenciar hechos de inferencias.
- Fuentes revisadas: `AGENTS.md`, `docs/PROGRESS.md`, `docs/PLAN.md`, `DatabaseInitializer`, conexión JDBC, modelos, servicios/DAO, FXML/CSS, JRXML/SQL, `pom.xml` y pruebas. Los estados de requisitos se cotejaron contra esta implementación y evidencia registrada.
- Verificación documental: revisión de enlaces relativos, estructura Markdown, trazabilidad RF/RNF y `git diff --check`. No se modificó código ejecutable; la última compilación/suite continúa siendo la de etapa 9C (`mvn clean package`, 48 pruebas aprobadas).
- Pendiente de recopilar para concluir análisis del negocio: establecimiento real, procesos AS-IS, participantes, entrevistas, métricas, permisos requeridos y restricciones fiscales/legales confirmadas por responsables.

## Etapa 9E — Diagramas UML — 2026-11-26

- Se creó `docs/uml/` con un caso de uso, un modelo de clases, un diagrama de arquitectura MVC, seis diagramas de actividades y siete diagramas de secuencia, más un README que explica la visualización de Mermaid.
- Los flujos cubren login/alta inicial, registro de producto, entradas/salidas/ajustes, venta, efectivo/cambio, ticket HTML, devolución `RESTOCK`/`DISCARD`, generación PDF y recomendación local. Todos describen la implementación existente.
- Se usaron clases/métodos observados en controladores, servicios, interfaces DAO, implementaciones SQLite, modelos y recursos. Las notas indican pendientes de permisos/gestión de usuarios, dashboard con datos reales, pagos alternativos y otros; no se dibujan como funciones entregadas.
- Verificación documental: conteo de 17 diagramas Mermaid, fences Markdown balanceados, enlaces locales y nombres rastreados a `src/main/java`; `git diff --check` sin errores. `mmdc` no está instalado, así que no se hizo render de imagen; los archivos fuente pueden abrirse en GitHub/visor Mermaid o Mermaid Live Editor.
- No se modificó código ejecutable. La última suite compilada permanece en etapa 9C: `mvn clean package`, 48 pruebas aprobadas.

## Etapa 9F — Manual de usuario y plan UX — 2026-11-26

- Se creó `docs/manual_usuario.md` con instrucciones de instalación, configuración, ejecución, login, Dashboard, catálogo, clasificaciones, inventario, POS, cobro, tickets, historial, devoluciones, reportes y análisis. Usuarios y Configuración avanzada se describen como pendientes; también se aclara que el Dashboard todavía no expone métricas reales y que Categorías se administra desde Productos.
- El manual se contrastó con README, FXML y controladores/servicios existentes. Describe el seed como catálogo de referencia (400 productos, clasificaciones y existencias de muestra), las ilustraciones compartidas, pago solo en efectivo, política actual sin desglose fiscal, reglas de stock/devolución y exportaciones disponibles. Incluye solución de problemas y límites de impresión física.
- Se creó `docs/ux/plan_pruebas_ux.md` con objetivo, metodología moderada, perfiles objetivo para mínimo tres participantes, ocho escenarios solicitados, criterios observables, tiempos, estados, guía del moderador, consentimiento y recomendaciones. La muestra es un plan de reclutamiento; no se afirma que haya participantes reclutados.
- Se crearon `docs/ux/formatos/registro_sesion.md` y `consolidado.csv` vacíos para registrar participante codificado, tarea, tiempo, errores, dificultades, comentarios, resultado, observaciones y evaluación. No hay sesiones ni resultados UX realizados.
- Se añadió índice en `docs/ux/README.md`, enlaces desde README y notas de trazabilidad a `docs/ARCHITECTURE.md`; la decisión de separar protocolo de resultados se registró como D-025. `docs/PLAN.md` marca 9F completada y deja explícitamente pendiente la ejecución real de sesiones UX.
- Verificación documental: revisión manual de rutas relativas, secciones requeridas, ocho tareas y plantillas vacías; `git diff --check` y validación estructural Markdown/CSV. No se cambió código ejecutable ni se ejecutó Maven en esta subetapa documental. La última compilación/suite verificable sigue siendo la de 9C: `mvn clean package`, 48 pruebas aprobadas; no se reejecutó en 9F.

## Estado global de la etapa 9

- Las subetapas **9A, 9B, 9C, 9D, 9E y 9F están completadas en sus entregables de repositorio**: catálogo/seed, estrategia de imágenes, pruebas, documentación académica, diagramas UML, manual y protocolo UX.
- Quedan actividades de validación fuera de esos entregables: ejecutar sesiones UX con al menos tres usuarios reales y registrar resultados; QA visual JavaFX en un escritorio accesible; recopilar datos reales del negocio/entrevistas. No se inventaron evidencias ni resultados para marcarlas como hechas.

## Corrección de módulos incompletos y navegación — 2026-11-26

- Se corrigió el problema de navegación: **Ventas** continúa cargando `sales.fxml`/`SalesHistoryController`; **Devoluciones** ahora carga `returns.fxml`/`ReturnsController` con pantalla propia e historial de devoluciones por venta. Usa los servicios/DAOs y esquema existentes, sin duplicar tablas ni trasladar SQL a UI.
- La pantalla dedicada permite buscar ventas por folio/cajero/fechas, revisar productos vendidos, cantidades ya devueltas y saldo, seleccionar devolución parcial/total, motivo y disposición `RESTOCK`/`DISCARD`, confirmar importe, consultar responsable/fecha e historial/detalle y exportar comprobante. `ReturnedSaleLine` expone también el importe restante para estimar correctamente devoluciones parciales posteriores. El `ReturnService`/`SqliteReturnDao` existentes conservan validación y transacción; pruebas de servicio existentes pasan. No se pudo completar prueba visual/interactiva del controlador por ausencia de display JavaFX utilizable.
- Categorías dejó de abrir un placeholder. Se creó `categories.fxml`/`CategoriesController` con búsqueda, listados de categorías/subcategorías, alta, edición, baja lógica y reactivación. Se extendió `ProductService`/`ProductDao` para consultar inactivos y activar categorías/subcategorías de forma explícita. La baja de categoría mantiene el comportamiento existente de baja lógica en productos/subcategorías; reactivar la categoría no reactiva automáticamente esos productos.
- El Dashboard ya no devuelve un snapshot vacío. `DashboardDao`/`SqliteDashboardDao` consulta desde SQLite ventas y número de operaciones del día, activos del catálogo, mínimo/agotados, ventas por hora, productos más vendidos, ventas recientes y alertas. El renderizado de la gráfica se conectó al snapshot; datos ausentes se muestran como cero/estados vacíos.
- Se auditó cada destino del sidebar. En esta revisión, POS, Productos, Inventario, Ventas, Reportes, Análisis, Categorías, Devoluciones y Usuarios tienen destinos funcionales. La pantalla avanzada de preferencias de Configuración sigue pendiente.
- `docs/REVISION_MODULOS.md` resume módulos, errores, correcciones, límites y funcionalidades pendientes. `docs/ARCHITECTURE.md` y `docs/DECISIONS.md` registran las nuevas capas y decisiones.
- Verificación final: `mvn clean test` — **BUILD SUCCESS**, 51 pruebas, 0 fallas, 0 errores, 0 omitidas. Incluye nueva integración SQLite del Dashboard (venta del día, conteo, top, recientes, tendencia y alertas), pruebas de reactivación de clasificaciones, y XML/bindings/rutas distintas para Categorías y Devoluciones. Una primera aserción falló solo por escala de `BigDecimal` (`30` vs `30.00`); se corrigió a comparación numérica y la suite completa final pasó.
- Limitación: FXML se revisó mediante parseo XML, recursos y bindings estáticos; no se afirma que se haya cargado visualmente ni validado con clics en JavaFX. La navegación `NavigationManager` para login/primer administrador/layout usa rutas classpath existentes y no requirió cambios; los destinos del menú están en `MainLayoutController`.

## Próxima verificación

Comandos documentados en `README.md`: `mvn test`, `mvn package` y `mvn javafx:run`. Ejecutar JavaFX en un escritorio con display accesible para validar visualmente login, POS, historial, devoluciones y vista previa de reportes.

## Administración de usuarios — 2026-11-26

- Se implementó administración de cuentas con búsqueda por nombre/usuario, filtros por rol/estado, alta, edición, desactivación/reactivación lógica, restablecimiento de contraseña y consulta de bitácora. El flujo se encuentra en `users.fxml`/`UsersController`, las reglas en `UserManagementService` y la persistencia transaccional en `SqliteUserAdministrationDao`.
- Se conserva la restricción de esquema existente: roles `ADMIN` y `CAJERO`. ADMIN accede a todas las capacidades del sistema. CAJERO puede abrir POS, consultar el catálogo y revisar sus propias ventas; los servicios imponen permisos además de ocultar destinos. SUPERVISOR no fue agregado porque no hay definición de permisos y requeriría una migración de la restricción de roles.
- Migración aditiva versión 6: añade nombres/apellidos a usuarios antiguos, bitácora administrativa con triggers de inmutabilidad y snapshots de cajero en ventas. La migración rellena nombres desde `display_name` y datos históricos de ventas sin borrar cuentas, ventas ni movimientos.
- Protección: hashes siguen usando PBKDF2-HMAC-SHA256 y salt aleatorio del `PasswordHasher`; no se registran credenciales. Se bloquean auto desactivación, auto cambio de rol y retiro del último administrador. Las cuentas se desactivan, no se eliminan. El acceso del cajero al historial filtra por su identidad.
- Se creó `docs/usuarios.md` y se actualizaron manual, arquitectura, decisiones y plan. Dashboard y Configuración aparecen en la matriz con las capacidades reales actuales; la pantalla avanzada de preferencias de Configuración continúa pendiente.
- Verificación: `mvn test` compiló 103 fuentes de producción y 21 fuentes de prueba y terminó en **BUILD SUCCESS: 59 pruebas, 0 fallas, 0 errores, 0 omitidas**. Incluye SQLite temporal para persistencia de cuentas, autenticación, duplicados, validaciones, cambio/reactivación, restablecimiento, auditoría, último administrador, snapshot de ventas y migración desde esquema legado con trigger de inmutabilidad; pruebas unitarias del mapa de permisos y chequeos XML/bindings FXML.
- `FxmlResourcesTest` valida XML, bindings y recursos de `users.fxml`; no se afirma una prueba de carga JavaFX visual. El entorno no expone un escritorio para abrir el módulo interactivamente.

## Módulo Configuración — 2026-11-26

- El sidebar abre ahora `settings.fxml`/`SettingsController` en vez del estado pendiente. La arquitectura agrega `AppSettings`, `TicketConfiguration`, `DatabaseSystemInfo`, `SettingsDao`, `SqliteSettingsDao` y `SettingsService`; las preferencias persisten en `app_setting` existente y las escrituras usan transacción.
- ADMIN puede editar nombre/propietario/dirección/teléfono/email/RFC/mensaje de ticket, guardar un logo local relativo, definir confirmación antes de venta/cancelación, formato de ticket y columnas visibles, y alternar alertas de stock bajo del Dashboard. El logo se almacena en `data/images/business/`; el renderer lo embebe en HTML como data URI local. La moneda sigue MXN y las ventas sin stock suficiente siguen prohibidas.
- Las preferencias de ticket se aplican en preview POS, detalle/reimpresión de venta, exportación HTML e impresión de la vista de texto. Las confirmaciones controlan el flujo existente del POS. El umbral bajo continúa por producto; desactivar alertas oculta la lista del Dashboard y conserva los conteos e inventario.
- La pestaña Sistema muestra conexión/`quick_check`, ruta/tamaño/fecha de la base, esquema y directorio de almacenamiento. El respaldo usa `SQLiteConnection.getDatabase().backup` (online backup), valida una copia temporal con `quick_check` y tabla de esquema, y solo la mueve al destino una vez validada. No existe restauración ni cambio de ruta desde la UI.
- Se creó `docs/configuracion.md`; README, manual, arquitectura, decisiones y plan describen las preferencias, reglas fijas, seguridad, respaldo y limitaciones. D-030 registra la decisión de usar `app_setting` y backup online.
- Verificación final: `mvn clean test` — **BUILD SUCCESS, 67 pruebas, 0 fallas, 0 errores, 0 omitidas**. Incluye persistencia entre instancias, validación, denegación CAJERO, ticket ajustado a preferencias, logo relativo validado, alerta Dashboard y respaldo SQLite/no sobrescritura. `FxmlResourcesTest` confirma XML, ids, handlers y recursos de `settings.fxml`; esto es validación estructural, no carga gráfica de controles.
- No se realizó QA visual ni impresión en hardware porque este entorno no expone un escritorio JavaFX. La exportación HTML y el respaldo sí se probaron con datos SQLite temporales.

## Corrección de compilación JasperReports y placeholder FXML — 2026-11-26

- Se reprodujo el fallo en la ruta modular JPMS: JasperReports 7.1.1 usaba el compilador JDK predeterminado, que toma `java.class.path`; al ejecutar con `module-path`, las clases Jasper no estaban en ese classpath de compilación de expresiones. En el primer smoke modular también se reprodujeron `NoClassDefFoundError` de Commons Logging, Collections, Jackson y BeanUtils porque Jasper carga esas dependencias de forma dinámica y no quedan todas resueltas por el módulo automático `jasperreports-core`.
- `pom.xml` alinea JasperReports core, PDF y `jasperreports-jdt` en 7.1.1. `ReportService.compile()` carga el JRXML del classpath y lo compila explícitamente mediante `JRJdtCompiler`/ECJ. `module-info.java` conserva JPMS y requiere los módulos de Jasper/JDT/ECJ y dependencias usadas en tiempo de ejecución (`org.apache.commons.logging`, `org.apache.commons.collections4`, Jackson y BeanUtils).
- `analytics.fxml` ahora asigna el estado vacío de `productsTable` mediante un `Label` dentro de `<placeholder>`; ya no pasa texto a una propiedad que requiere `Node`. `FxmlResourcesTest` valida esta estructura y la conservación exacta del mensaje.
- Verificación: `mvn clean test` — BUILD SUCCESS, 75 pruebas, 0 fallas/errores/omisiones; `mvn -q package` terminó y produjo el JAR modular. Smoke adicional con `java -m` y un module-path JPMS real: compiló/llenó los 16 JRXML y generó PDF y CSV para cada reporte contra la base local en solo lectura; inventario general produjo 400 filas/24 páginas, inventario de bajo stock 151 filas/9 páginas. No se escribió en la base existente. Se intentó cargar Analytics con FXMLLoader, pero JavaFX no pudo inicializar su toolkit/pipeline en el entorno sin escritorio; el cambio de Node y el texto se validaron estructuralmente con `FxmlResourcesTest`, no como una carga visual completa.
- Advertencias no bloqueantes observadas: ECJ 3.21.0 es un módulo automático basado en nombre de archivo y SQLite advierte sobre acceso nativo restringido en Java 21; el build y smoke finalizaron correctamente. Se registra la primera para revisar antes de distribuir como artefacto modular.
