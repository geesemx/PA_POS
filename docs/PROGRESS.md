# Progreso real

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
- Se implementaron 13 pares de JRXML/SQL: inventario general, por categoría y subcategoría, bajo stock; ventas diarias, por periodo y categoría, más vendidos; devoluciones por periodo y productos devueltos; ingresos por periodo, comparativo mensual y estadísticas generales.
- Las consultas ejecutan sobre SQLite real desde `SqliteReportDao` con `PreparedStatement` y filtros enlazados; el SQL vive en recursos por separado para mantener los controladores y los JRXML sin lógica JDBC.
- El selector de reportes carga filtros de fecha, categoría, subcategoría y usuario desde la base. Top productos acepta límite; las fechas pueden delimitar uno o ambos extremos.
- `ReportService` valida filtros, compila/cachea cada JRXML, rellena desde filas JDBC y exporta PDF. `ReportPreviewRenderer` convierte páginas mediante Jasper `Graphics2D` a PNG para vista previa JavaFX; no se utiliza Swing.
- Los informes presentan marca tipográfica B, título, periodo, fecha/hora, encabezados, totales cuando corresponden, pie y página. Sin resultados se muestra un estado vacío Jasper, nunca filas ficticias.
- Las agrupaciones de ventas por categoría usan la categoría actual de cada producto: las ventas antiguas no guardan snapshot de categoría/subcategoría.
- Verificación: `mvn package` — BUILD SUCCESS; 33 pruebas ejecutadas, 0 fallas/errores (incluye compilación y llenado de los 13 JRXML, consultas con filtro, renderizado PNG y exportación PDF); `git diff --check` sin errores.
- Pendiente: QA visual de módulo/diálogo en escritorio con display accesible. La vista previa de página se verifica por renderizado PNG en pruebas headless, no en una ventana real.

## Etapa 8 — Análisis inteligente — 2026-11-24

- Se conectó el destino Análisis inteligente al panel FXML con filtros de periodo, indicadores de ventas/devoluciones/neto/operaciones/alertas, gráfica diaria, resumen textual y tabla de rotación/reabastecimiento.
- `SqliteAnalyticsDao` consulta ventas completadas, devoluciones registradas, productos activos, stock, mínimo y unidades históricas vendidas en SQLite mediante JDBC y fechas parametrizadas; no fabrica datos ni requiere API externa.
- `AnalyticsService` calcula promedio diario solo con intervalo completo, cobertura (`stock / promedio diario`) y sugerencia (`ceil(max(stock mínimo, promedio diario × 14 días) - existencia)`). Sin intervalo completo usa solamente el mínimo configurado y declara la base limitada. Agotado y mínimo/bajo stock se priorizan en la tabla.
- La interfaz explica que la sugerencia es una referencia estadística y no contempla proveedor, empaque, caducidad o estacionalidad. Venta neta se muestra como ventas brutas menos devoluciones, sin llamarla utilidad.
- Verificación: `mvn package` — BUILD SUCCESS; 37 pruebas, 0 fallas/errores. Las nuevas pruebas JDBC cubren ventas, devoluciones, existencias, sugerencia de compra, historial limitado, periodo inválido y recursos FXML. `git diff --check` sin errores.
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
| Etapa 7: JasperReports | Implementada; QA visual pendiente | 13 consultas JRXML/SQL compiladas y llenadas, filtros JDBC, vista previa PNG y exportación PDF cubiertos por pruebas. |
| Etapa 8: Análisis inteligente | Implementada; QA visual pendiente | Análisis local determinista de ventas/inventario, cobertura, recomendaciones, alertas y tendencia; 37 pruebas pasan. No requiere API externa. |

## Próxima verificación

Comandos documentados en `README.md`: `mvn test`, `mvn package` y `mvn javafx:run`. Ejecutar JavaFX en un escritorio con display accesible para validar visualmente login, POS, historial, devoluciones y vista previa de reportes.
