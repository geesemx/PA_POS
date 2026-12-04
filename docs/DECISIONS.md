# Decisiones técnicas

## D-054 — Paridad visual y modularización MVC del cliente Rust (`egui`)

- **Estado:** Aceptada e implementada en la rama `rust`.
- **Decisión:** Separar el cliente `rust/bienestar_pos` en módulos MVC (`controller/`, `view/`, `service.rs`, `dao/`) y replicar el sistema visual claro de Bienestar POS (sin sidebar, barra superior de píldoras, login por tarjetas clicables, POS de 2 columnas, autorización de supervisor auditada y modales estructurados de Cobro/Corte X/Corte Z/Devoluciones) usando exclusivamente primitivas nativas de `egui`/`eframe` ya presentes en el `Cargo.lock` offline.
- **Motivo:** Mantener consistencia visual y operativa con la versión Java rediseñada sin introducir dependencias externas ni frameworks web, conservando la base SQLite y las reglas transaccionales existentes.

## D-053 — Migración gradual de Java a Rust

- **Estado:** Aceptada para la rama `rust`; ejecución en curso.
- **Decisión:** Portar la aplicación a un cliente de escritorio Rust nativo, mantener SQLite como persistencia durante la migración y conservar Java hasta validar paridad funcional. El nuevo checkout debe preservar las transacciones, autorizaciones, idempotencia e historial inmutable existentes.
- **Motivo:** Permitir una transición verificable sin interrumpir el POS operativo ni perder datos. No se permite declarar sustitución completa mientras haya módulos o pruebas funcionales solo en Java.

## D-052 — Reutilización de diálogos operativos

- **Estado:** Aceptada para el mantenimiento de caja y devoluciones.
- **Decisión:** Mantener los flujos de corte X/Z y devolución en componentes de diálogo reutilizables, con autorización y persistencia delegadas a los servicios existentes. Los diálogos de corte pueden ocupar pantalla completa para mostrar el arqueo y el resumen operativo.
- **Motivo:** Reducir duplicación de interfaz y dar espacio a los datos de operación sin trasladar reglas de negocio a los controladores.

## D-001 — Arquitectura MVC por capas

- **Estado:** Aceptada como requisito del proyecto.
- **Decisión:** Organizar la aplicación de escritorio en Model, View (FXML/CSS), Controller, Service, DAO y Util. Mantener SQL fuera de controladores y reglas de negocio fuera de FXML y DAO.
- **Motivo:** Cumplir las restricciones académicas y permitir separar interfaz, reglas y persistencia.

## D-002 — Persistencia JDBC relacional

- **Estado:** Aceptada como requisito; motor pendiente.
- **Decisión:** Usar JDBC, consultas parametrizadas y transacciones para operaciones críticas. Reutilizar obligatoriamente las clases de conexión del profesor si se encuentran disponibles; de lo contrario, aislar una integración provisional documentada.
- **Motivo:** Cumplir requisitos y proteger la consistencia de las operaciones del POS.

## D-003 — Alcance por etapas

- **Estado:** Aceptada.
- **Decisión:** Implementar solo la etapa indicada por cada prompt posterior y actualizar el progreso con evidencia verificable.
- **Motivo:** Evitar adelantar módulos y conservar trazabilidad académica.

## D-004 — Checkout actual sin base de código

- **Estado:** Observación inicial.
- **Decisión:** No tomar ni modificar otros proyectos cercanos como sustituto del checkout `BienestarPOS`; mantener el alcance en esta raíz.
- **Motivo:** La carpeta asignada carece de fuentes y su `.git` está vacío. La implementación funcional necesita que el código base esté disponible aquí o que una etapa pida explícitamente crearlo.

## D-005 — SQLite como base inicial

- **Estado:** Aceptada para etapa 1.
- **Decisión:** Usar SQLite con JDBC como base local y crear `app_user` y `app_setting` al arranque. Guardar la ruta por propiedad `bienestarpos.db.path` con valor predeterminado `data/bienestarpos.db`.
- **Motivo:** La etapa solicita un motor inicial simple, persistente y relacional; no se encontraron dependencias de conexión del profesor.

## D-006 — Sin usuario predeterminado

- **Estado:** Aceptada provisionalmente.
- **Decisión:** No insertar contraseñas o cuentas conocidas en instalaciones nuevas. El hash del login se valida con PBKDF2-HMAC-SHA256.
- **Motivo:** Evitar credenciales compartidas o persistencia de contraseñas en texto plano. El alta segura inicial queda pendiente de definición/etapa.

## D-007 — Validación JavaFX sin display

- **Estado:** Limitación del entorno.
- **Decisión:** Mantener pruebas headless de XML y recursos; la carga real de controles y ventana debe verificarse en escritorio con display accesible.
- **Motivo:** JavaFX GTK no puede abrir el `DISPLAY=:0` en el entorno actual y no hay `xvfb-run` instalado.

## D-008 — Dashboard sin datos fabricados

- **Estado:** Aceptada para etapa 2.
- **Decisión:** `DashboardService` entrega un `DashboardSnapshot` vacío; el controlador muestra guiones y estados vacíos mientras no existan datos persistidos de catálogo, inventario y ventas.
- **Motivo:** Las tablas de negocio aún no están implementadas y la interfaz no debe presentar números simulados como información real.

## D-009 — Navegación explícita por etapas

- **Estado:** Aceptada para etapa 2.
- **Decisión:** Los once destinos solicitados tienen acciones conectadas; módulos futuros muestran una pantalla de estado pendiente identificada.
- **Motivo:** Mantener un shell navegable sin sugerir funcionalidad que todavía no existe.

## D-010 — Catálogo relacional y bajas lógicas

- **Estado:** Aceptada para etapa 3.
- **Decisión:** Guardar categorías, subcategorías y productos en tablas SQLite normalizadas, con código interno único, barcode único cuando exista y FK compuesta `(subcategory_id, category_id)`.
- **Motivo:** Aplicar integridad en persistencia y evitar asignaciones de subcategoría incompatibles. Las bajas se registran mediante `active=0`; la baja de categoría desactiva sus productos y subcategorías dependientes.

## D-011 — Imágenes locales por identificador generado

- **Estado:** Aceptada para etapa 3.
- **Decisión:** Copiar imágenes aceptadas a `data/images/products` con nombre UUID y guardar ruta relativa a la raíz de datos; limitar tamaño a 8 MB y validar extensión/firma.
- **Motivo:** Evitar guardar rutas de selección arbitrarias, nombres con colisiones o contenido que no coincida con la extensión.

## D-012 — Política de stock no negativo e historial inmutable

- **Estado:** Aceptada para etapa 4.
- **Decisión:** Toda entrada, salida o ajuste calcula el saldo nuevo y actualiza `product.stock` junto con un registro en `inventory_movement`, en una transacción JDBC con comparación del saldo anterior. Se rechazan resultados negativos. No se permiten UPDATE ni DELETE del historial.
- **Motivo:** Evitar saldos inconsistentes y conservar auditoría verificable. Las ventas y devoluciones quedan representadas como tipos reservados para su integración en etapas posteriores.

## D-013 — Atribución a sesión autenticada

- **Estado:** Aceptada para etapa 4.
- **Decisión:** Asociar cada movimiento con `app_user.id` activo de la sesión. En instalaciones sin usuarios, mostrar un flujo de alta de primer administrador con contraseña PBKDF2; no se crean credenciales conocidas por defecto.
- **Motivo:** El historial necesita identificar una persona responsable y no puede atribuir cambios a una cuenta ficticia.

## D-014 — Venta atómica e idempotente

- **Estado:** Aceptada para etapa 5.
- **Decisión:** Persistir venta, renglones, pago en efectivo, actualización de existencias y movimiento `SALE` dentro de una única transacción SQLite. Cada intento lleva una clave de idempotencia única; las ventas y sus detalles/pagos son inmutables.
- **Motivo:** Un error no debe dejar cargos, ventas o existencias parcialmente registrados; reintentos tampoco deben cobrar dos veces.

## D-015 — Política comercial de precios e impuestos

- **Estado:** Aceptada provisionalmente para etapa 5.
- **Decisión:** No se calcula impuesto en esta etapa. El precio de venta guardado en el catálogo se trata como el importe comercial cobrado al cliente; no se desglosa ni se adiciona impuesto. Se guarda `tax_mode=NONE` para hacer explícita la configuración inicial.
- **Motivo:** El alcance no define reglas de impuestos y no se deben inferir obligaciones fiscales. Cualquier política futura requiere configuración y definición explícitas.

## D-016 — Ticket imprimible exportado a HTML

- **Estado:** Aceptada provisionalmente para etapa 5.
- **Decisión:** Generar vista previa en texto, permitir impresión por `PrinterJob` y exportación HTML local con CSS de impresión para 80 mm.
- **Motivo:** Permitir reimpresión desde JavaFX cuando hay una impresora configurada y conservar una salida alternativa imprimible desde el navegador.

## D-017 — Devoluciones como registros compensatorios inmutables

- **Estado:** Aceptada para etapa 6.
- **Decisión:** No editar ventas ni renglones originales. Cada devolución conserva folio propio, venta y renglón relacionados, fecha, usuario, motivo, cantidades y reembolso; los triggers impiden actualizar o borrar sus registros.
- **Motivo:** El historial de venta debe permanecer fiel al cobro original y cada corrección debe quedar auditada como una operación separada.

## D-018 — Disposición del producto devuelto

- **Estado:** Aceptada para etapa 6.
- **Decisión:** Cada renglón indica `RESTOCK` o `DISCARD`. `RESTOCK` incrementa existencias y registra movimiento `RETURN` en la misma transacción. `DISCARD` conserva el producto, cantidad y condición en la devolución, pero no genera entrada de inventario ni incrementa stock.
- **Motivo:** Los artículos dañados, abiertos o no aptos para venta no deben aparecer disponibles. Su descarte sigue siendo auditable desde el comprobante de devolución.

## D-019 — JasperReports 7 y vista previa JavaFX

- **Estado:** Aceptada para etapa 7.
- **Decisión:** Usar JasperReports 7.1.1 y su módulo PDF. Cada reporte tiene plantilla JRXML 7 y SQL en un recurso `.sql`; `SqliteReportDao` ejecuta consultas estáticas con `PreparedStatement`. La vista previa renderiza página por página a PNG con `JRGraphics2DExporter` y la presenta con `ImageView` de JavaFX, sin integrar un visor Swing.
- **Motivo:** Separar presentación de SQL, conservar filtros enlazados y producir PDF verificable con la librería solicitada. JasperReports 7 cambió el formato JRXML; las plantillas se escriben en el formato nuevo en vez de reutilizar el formato 6.

## D-020 — Clasificación histórica para reportes

- **Estado:** Aceptada para etapa 7.
- **Decisión:** Los reportes asocian las líneas de venta a la clasificación actual del producto porque las ventas existentes no guardan una instantánea de categoría/subcategoría. Los informes agregados por categoría suman las líneas coincidentes; los informes por folio/día incluyen la venta completa cuando contiene al menos un producto de la categoría elegida.
- **Motivo:** Evitar inventar datos de clasificación históricos que no existen en el esquema actual. Una reclasificación futura puede cambiar la agrupación de ventas pasadas; los reportes por venta mantienen el total del cobro original.

## D-021 — Análisis local de ventas y reabastecimiento

- **Estado:** Aceptada para etapa 8.
- **Decisión:** El análisis inicial es determinista y local: consulta ventas completadas, líneas, devoluciones, existencias y mínimo configurado desde SQLite. El promedio diario requiere fechas de inicio y fin; la cobertura es `existencia / promedio diario`; el objetivo es 14 días de cobertura; la sugerencia es `ceil(max(mínimo, promedio × 14) - existencia)`, sin permitir valores negativos. Sin periodo completo no se extrapola demanda y se indica base limitada; solo se cubre el faltante contra el mínimo configurado. Menos de 14 días se etiqueta como historial limitado.
- **Motivo:** Entregar recomendaciones reproducibles y disponibles sin API ni costo, evitando presentar estimaciones como predicciones seguras. Esta regla no considera lead time, múltiplos de compra, caducidad, temporada ni pedidos pendientes.
- **Privacidad y extensión:** Un adaptador futuro `InsightProvider` puede recibir únicamente el resumen agregado que sea necesario, solo si el usuario/configuración lo habilita; la API local no lo instancia y la ausencia del proveedor no afecta la operación. Credenciales se leerían en tiempo de ejecución de un almacén seguro del sistema, jamás del código ni de la base SQLite. No enviar nombres de clientes, usuarios, folios ni líneas identificables por defecto. El resumen estadístico local permanece como fuente verificable; texto externo se identificaría como generado, no modificaría cifras, y no es condición para usar el módulo.

## D-022 — Separación de pruebas por etiquetas JUnit

- **Estado:** Aceptada para etapa 9C.
- **Decisión:** Las pruebas usan las etiquetas `unit` e `integration`; los perfiles Maven `unit-tests` e `integration-tests` permiten ejecutar cada grupo por separado, mientras `mvn test` conserva la ejecución completa. Las pruebas de integración crean su propia SQLite temporal con JUnit `@TempDir`.
- **Motivo:** Validar reglas aisladas y persistencia real sin tocar datos del usuario, con resultados reproducibles.

## D-023 — Especificación académica basada en evidencia

- **Estado:** Aceptada para etapa 9D.
- **Decisión:** Los requisitos, estados, características de calidad y evidencias documentados deben trazarse al código, pruebas o necesidades explícitamente suministradas. Los datos faltantes del negocio se dejan como preguntas/plantillas; las referencias ISO se usan como estructura orientativa y no como declaración de certificación.
- **Motivo:** Mantener una especificación revisable y académicamente útil sin convertir supuestos en hechos ni presentar una evaluación formal inexistente.

## D-024 — Diagramas Mermaid trazados al código

- **Estado:** Aceptada para etapa 9E.
- **Decisión:** Los diagramas UML se mantienen como fuente Mermaid bajo `docs/uml/`, agrupados por tipo. Se incluyen solo clases, métodos, actores y flujos observados; estados no implementados se anotan por separado.
- **Motivo:** Mantener diagramas editables y revisables junto al código, evitando que una imagen exportada o una propuesta futura se confunda con el comportamiento actual.

## D-025 — Manual y evaluación UX basados en evidencia

- **Estado:** Aceptada para etapa 9F.
- **Decisión:** Documentar los flujos disponibles y marcar los destinos pendientes del código. El plan UX exige al menos tres participantes reales, consentimiento y entorno de prueba; las plantillas permanecen vacías hasta observar sesiones. La ejecución y sus hallazgos se reportan por separado del protocolo.
- **Motivo:** Evitar instrucciones engañosas y preservar la integridad académica al distinguir el plan de investigación de resultados efectivamente recopilados.

## D-026 — Vistas dedicadas para categorías y devoluciones

- **Estado:** Aceptada para la revisión de módulos.
- **Decisión:** Categorías y Devoluciones tienen FXML/controladores propios. Ventas conserva su historial/ticket; Devoluciones usa `ReturnService` y DAO existentes para consultar ventas, cantidades pendientes, disposición, confirmación, historial y comprobante. Categorías delega su persistencia a `ProductService`/`ProductDao`; reactivar una clasificación no reactiva productos automáticamente.
- **Motivo:** Evitar que distintos destinos del menú presenten la misma vista y mantener las reglas de negocio/transacciones existentes en las capas de servicio/DAO.

## D-027 — Dashboard respaldado por métricas SQLite

- **Estado:** Aceptada para la revisión de módulos.
- **Decisión:** `DashboardDao` concentra consultas de lectura; el servicio pide snapshot del día actual. Métricas ausentes por falta de ventas se muestran como cero y listas/gráficos mantienen estados vacíos; no se usan datos simulados.
- **Motivo:** El catálogo, inventario y ventas ya están persistidos, por lo que conservar un dashboard permanentemente vacío ocultaba capacidades existentes.

## D-028 — Roles iniciales y administración segura de cuentas

- **Estado:** Aceptada para el módulo de usuarios.
- **Decisión:** Mantener los únicos roles definidos por el esquema vigente (`ADMIN`, `CAJERO`). `AccessControlService` aplica permisos en vistas y servicios; CAJERO puede usar POS, leer productos y consultar exclusivamente ventas propias. Todas las demás capacidades actuales requieren ADMIN.
- **Motivo:** No existe una definición de permisos aprobada para `SUPERVISOR`; añadirlo sin política coherente crearía permisos ambiguos y exigiría alterar la restricción del esquema.

## D-029 — Identidad histórica y auditoría de administración

- **Estado:** Aceptada para el módulo de usuarios.
- **Decisión:** No borrar cuentas; desactivarlas y conservar sus referencias. Guardar un snapshot de usuario/nombre en nuevas ventas y backfill en las existentes. Registrar cambios administrativos en una tabla append-only sin contraseñas ni hashes. Proteger la última cuenta ADMIN activa.
- **Motivo:** Preservar trazabilidad de ventas e inventario aunque cambie el nombre de cuenta y evitar el bloqueo administrativo por error.

## D-030 — Preferencias de configuración y respaldo SQLite

- **Estado:** Aceptada para el módulo Configuración.
- **Decisión:** Persistir preferencias con claves en `app_setting`, sin tabla adicional. Mantener moneda MXN y prohibición de stock insuficiente como reglas fijas; permitir configurar confirmaciones, presentación de tickets y visibilidad de alertas. Guardar logos dentro de `bienestarpos.data.dir`. Para respaldos usar la API online backup del driver SQLite, validar un archivo temporal y moverlo al destino tras `quick_check`. No habilitar restauración ni modificación de la ruta activa en esta etapa.
- **Motivo:** Dar personalización segura sin cambiar reglas monetarias/inventario no diseñadas para configuración, y generar copias consistentes mientras SQLite controla transacciones activas.

## D-031 — Extensión de reportes con CSV y cortes verificables

- **Estado:** Aceptada para completar el módulo de reportes.
- **Decisión:** Mantener JasperReports/PDF como documento paginado y exportar CSV directamente desde las mismas filas JDBC ya verificadas. Agregar filtros parametrizados y resúmenes/gráficas JavaFX sobre datos reales. No calcular utilidad histórica mientras `sale_line` no conserve costo de adquisición por transacción.
- **Motivo:** Ampliar el análisis operativo con cajero, pago, producto y detalle de devoluciones sin duplicar la persistencia ni presentar precios de compra actuales como costos históricos.

## D-032 — Compilación JRXML en el entorno modular

- **Estado:** Aceptada para corregir la compilación de reportes.
- **Decisión:** Fijar `jasperreports`, PDF y `jasperreports-jdt` a la misma versión 7.1.1; invocar `JRJdtCompiler` desde `ReportService` después de cargar el JRXML. Mantener JPMS y declarar en `module-info.java` JDT/ECJ y los módulos runtime que Jasper carga como extensiones, sin eliminar el descriptor modular.
- **Motivo:** El compilador JDK predeterminado deriva el classpath desde `java.class.path`, incompleto en el lanzamiento modular de JavaFX; además, el módulo automático Jasper core no incorpora todos sus módulos de ejecución al grafo JPMS. Así se evita depender de fallback y se conserva la arquitectura modular.

## D-033 — Turno único inicial de caja

- **Estado:** Aceptada para subetapa 10B; extensible.
- **Decisión:** La primera implementación identifica una terminal lógica estable (`CAJA-1`) y SQLite impide más de un turno abierto en ella mediante índice único parcial. El modelo conserva `terminal_code` para habilitar varias cajas más adelante. Aperturas, movimientos y auditoría se escriben transaccionalmente; los movimientos y eventos de auditoría no se actualizan ni eliminan.
- **Motivo:** Asegurar exclusión de turnos duplicados incluso ante intentos concurrentes sin introducir una interfaz de administración de terminales todavía.

## D-034 — Permisos de operación de turno para CAJERO

- **Estado:** Aceptada para subetapa 10B.
- **Decisión:** `CAJERO` puede abrir caja, registrar movimientos, consultar el estado/corte X y cerrar su turno; la consulta global del historial queda reservada a `ADMIN`.
- **Motivo:** El cajero requiere administrar su turno operativo; el historial de otros usuarios necesita acceso administrativo separado.

## D-035 — Método de reembolso persistido

- **Estado:** Aceptada para subetapa 10C.
- **Decisión:** Cada devolución nueva requiere método `CASH`, `CARD` o `TRANSFER`. Solo efectivo crea movimiento `REFUND`; las filas históricas reciben `UNKNOWN` y quedan excluidas de efectivo esperado.
- **Motivo:** La tabla de devoluciones previa no contenía medio de pago; no es válido inferir que un reembolso histórico redujo el cajón.

## D-036 — Vista operativa de caja sobre movimientos persistidos

- **Estado:** Aceptada para subetapa 10D.
- **Decisión:** El estado de caja se deriva de los movimientos asociados al turno y muestra la lista persistida más reciente primero. Las operaciones manuales usan formularios JavaFX coordinados por `CashController`; los cálculos y autorización permanecen en servicio/DAO.
- **Motivo:** Mantener la interfaz alineada con el libro de movimientos y evitar saldos editables o ficticios.

## D-037 — Corte X como snapshot inmutable

- **Estado:** Aceptada para subetapa 10E.
- **Decisión:** Cada corte X persiste folio, turno, usuario, hora y snapshot JSON de ventas, movimientos y efectivo esperado; generar un corte no cierra ni reinicia el turno.
- **Motivo:** Conservar los valores observados en cada consulta parcial para su reproducción histórica.

## D-038 — Cierre Z con validación del libro observado

- **Estado:** Aceptada para subetapa 10F.
- **Decisión:** El servicio envía el efectivo esperado y número de movimientos leídos al DAO; el cierre vuelve a validarlos en la transacción. Si el libro cambió durante el conteo, se cancela y requiere repetir el arqueo. La actualización de turno, reporte Z, detalle por denominación y auditoría se confirma o revierte completa.
- **Motivo:** Evitar cerrar con conteo comparado contra una versión distinta de los movimientos que quedan asociados al corte.

## D-039 — Historial y salida imprimible de caja

- **Estado:** Aceptada para subetapa 10G.
- **Decisión:** Limitar historial de cortes por usuario (CAJERO) o acceso global (ADMIN). Mostrar snapshots persistidos y permitir exportación HTML imprimible e impresión con `PrinterJob`; el flujo de caja no depende de JasperReports.
- **Motivo:** Mantener disponibles los comprobantes aun si la integración Jasper de caja aún no está definida, sin bloquear consultas o cierres.

## D-040 — Inmutabilidad SQLite del libro de caja

- **Estado:** Aceptada para subetapa 10H.
- **Decisión:** Triggers impiden editar/eliminar movimientos, auditoría, snapshots X/Z, denominaciones arqueadas, turnos eliminados y turnos cerrados ya confirmados. El cierre conserva su única transición válida `OPEN` a `CLOSED`.
- **Motivo:** La restricción de inmutabilidad debe proteger los datos aunque una operación intente omitir los servicios.

## D-041 — Clasificación y referencia de gastos de caja

- **Estado:** Aceptada para subetapa 10H.
- **Decisión:** Guardar categoría de gasto separada del concepto y permitir referencia/comprobante opcional; guardar por separado si el gasto generó salida física.
- **Motivo:** Hacer consultables las categorías y asegurar que gastos no pagados desde caja no reduzcan efectivo esperado.

## D-042 — Turno de caja ligado a la sesión autenticada

- **Estado:** Aceptada para el flujo de entrada al POS.
- **Decisión:** Al entrar, la aplicación exige un turno abierto por el mismo usuario; si no existe, presenta la apertura y cancelar devuelve al login. El DAO de ventas asocia la operación únicamente al turno abierto por el cajero autenticado.
- **Motivo:** Evitar que dos cuentas operen el mismo cajón o registren ventas atribuidas a un turno ajeno, incluso si se omite la interfaz.

## D-043 — Catálogo POS bajo demanda

- **Estado:** Aceptada para la ergonomía del POS.
- **Decisión:** Mantener escaneo y carrito en la vista principal; cargar el catálogo real en diálogo modal con filtros y tarjetas cuando el usuario lo solicite. El reloj permanece ligado al ciclo de vida de la vista JavaFX.
- **Motivo:** Reducir carga visual permanente y mantener el flujo rápido de caja centrado en artículos seleccionados y cobro.

## D-044 — Autorizaciones de cambios restringidos en carrito

- **Estado:** Aceptada para seguridad de operaciones POS.
- **Decisión:** Exigir reautenticación de un ADMIN activo distinto del solicitante para disminuir cantidades, quitar líneas, cancelar ventas con artículos o aumentar descuentos. Registrar cada aprobación como evento inmutable del libro de auditoría de caja con el contexto de la operación.
- **Motivo:** Comprobar autorización real y mantener atribución/auditoría vinculada al turno sin crear un sistema paralelo de cuentas.

## D-045 — Operación de caja accesible desde el POS

- **Estado:** Aceptada para el flujo del cajero.
- **Decisión:** Exponer entradas, retiros, consulta, corte X y corte Z desde el punto de venta con atajos F6–F9. El cierre Z no está disponible mientras haya artículos pendientes en el carrito.
- **Motivo:** Evitar cambios de pantalla en acciones frecuentes y proteger el cierre contra ventas sin resolver.
# 2026-11-29 — Rediseño operativo del POS

- La pantalla del POS adopta dos paneles responsivos dentro del espacio disponible: carrito y escáner, más resumen y acciones principales. El encabezado presenta fecha y reloj en etiquetas separadas y datos tomados de la sesión/caja real.
- Se unifican los atajos del flujo visible del brief: F2 búsqueda y F12 cobro. F6–F9 se mantienen para operaciones auditadas de caja. Los accesos gerenciales reutilizan navegación y módulos existentes para conservar autorización y persistencia.
- El catálogo visual conserva su implementación actual; navegación por flechas y selección avanzada se atienden en la etapa de búsqueda. El cobro permanece en efectivo hasta la etapa de métodos de pago.

## D-046 — Búsqueda POS seleccionable con teclado

- **Estado:** Aceptada para la búsqueda del catálogo en caja.
- **Decisión:** Presentar resultados reales en tabla; flechas recorren resultados disponibles, Enter agrega el seleccionado, doble clic/botón confirma y Escape cierra. Los productos con existencia cero se deshabilitan; SKU/barcode exactos se aceptan en escaneo.
- **Motivo:** Alinear el flujo del cajero con teclado/lector sin duplicar el catálogo ni el control de stock del carrito.

## D-047 — Conservar el desglose del fondo de apertura

- **Estado:** Aceptada para apertura de caja.
- **Decisión:** Si el cajero captura denominaciones, validarlas contra el catálogo de denominaciones y el fondo declarado, y persistir sus cantidades en `cash_opening_count_detail` dentro de la misma transacción que abre turno, registra movimiento inicial y auditoría. Mantener importes rápidos como relleno de campo, sin confirmar automáticamente.
- **Motivo:** El conteo debe servir como evidencia durable de la apertura y no quedar como cálculo efímero de interfaz.

## D-048 — Un resumen de pago inmutable por venta

- **Estado:** Aceptada para pagos con tarjeta y mixtos.
- **Decisión:** Mantener una fila inmutable por venta y persistir en columnas las asignaciones netas de efectivo, tarjeta y transferencia, además del efectivo recibido, cambio y referencia de tarjeta. Agregar `MIXED` para clasificar la venta; filtros por método incluyen las ventas mixtas que contienen dicho método. Migrar filas previas preservando importes y método.
- **Motivo:** Evitar multiplicar ventas en historial/reportes y mantener correctamente el ingreso de efectivo neto sin que tarjeta/transferencia afecten el arqueo.

## D-049 — Vista dedicada de apertura de caja y flujo de cambio de turno

- **Estado:** Aceptada para el rediseño operativo tipo tienda de conveniencia.
- **Decisión:** Separar la apertura inicial obligatoria en `cash-opening.fxml`/`CashOpeningController` (con desglose de billetes desplegable) y mostrarla directamente desde `MainLayoutController` cuando el usuario no tiene turno abierto, redirigiendo al POS al confirmar. Incorporar `Cambio de turno` como flujo explícito que ejecuta arqueo/corte Z y cierra la sesión automáticamente para dar paso al siguiente cajero.
- **Motivo:** Alinear la experiencia visual con las cuatro pantallas de referencia y garantizar relevos limpios de turno sin compartir sesiones ni omitir el corte Z.

## D-050 — Rol operativo ENCARGADO y acceso opcional al POS para ADMIN

- **Estado:** Aceptada (esquema versión 12).
- **Decisión:** Incorporar `UserRole.ENCARGADO` con migración segura de `app_user`, otorgándole permisos de POS, devoluciones, retiros, historial completo de cortes y autorización de operaciones restringidas de cajeros (junto con `ADMIN`). Dirigir a `ADMIN` directamente al Dashboard al iniciar sesión y permitirle abrir el POS de forma opcional.
- **Motivo:** Reflejar la operación real de tienda de conveniencia (cajero, encargado de turno y administrador) evitando obligar al administrador a abrir caja cuando solo realiza tareas administrativas.

## D-051 — Conversión del motor de cálculo POS a Rust sin dependencias externas

- **Estado:** Aceptada.
- **Decisión:** Convertir el módulo de cálculo de ventas, carrito y pagos (`SaleCalculator`, `ShoppingCart`, `CashPaymentProcessor` y consolidación de pagos mixtos) en un crate Rust autocontenido bajo `rust/pos_engine/` usando enteros escalados `i128` con redondeo `HALF_UP` para replicar exactamente `BigDecimal` de Java sin depender de crates externos.
- **Motivo:** Cumplir el requisito académico de conversión a Rust con equivalencia verificable 1:1, compilación reproducible offline y manejo tipado de errores (`Result<T, PosError>`).

## D-052 — Reutilización de `Scene` en `NavigationManager` para conservar pantalla completa y estado maximizado

- **Estado:** Aceptada.
- **Decisión:** En lugar de reemplazar el `Scene` del `Stage` principal con dimensiones fijas en cada navegación (`showLogin`, `showFirstAdmin`, `showHome`), `NavigationManager` reutiliza el `Scene` existente mediante `scene.setRoot(root)` y preserva los modos `fullScreen` y `maximized` (en modo ventana normal solo amplía dentro de los límites visuales del monitor sin encoger ventanas ya agrandadas).
- **Motivo:** En JavaFX sobre Windows, llamar a `stage.setScene(new Scene(root, w, h))` invoca redimensionamiento nativo y saca la aplicación del estado maximizado/pantalla completa al iniciar sesión, cerrar sesión o concluir un Corte Z con cambio de turno.

## D-053 — Port de pagos con tarjeta y mixtos a checkout Rust

- **Estado:** Implementado en el port Rust; paridad general pendiente.
- **Decisión:** Reutilizar `pos_engine::CashPaymentProcessor::consolidate` para validar importes y métodos de pago. Guardar un resumen por venta, referencia de tarjeta y clasificación `CASH`/`CARD`/`MIXED`; crear movimiento de caja solo por efectivo neto aplicado y auditar las ventas totalmente electrónicas sin inventar entrada de efectivo.
- **Motivo:** Mantener la cuadratura de caja consistente con los pagos alternativos ya soportados por la aplicación Java.

## D-054 — Arqueo Z Rust por denominación

- **Estado:** Implementado para el cierre Z.
- **Decisión:** Reutilizar el catálogo de 12 denominaciones de efectivo y guardar cada cantidad validada en `cash_count_detail`; calcular el total contado y anexar el desglose al snapshot Z dentro de la misma transacción del cierre. Exigir motivo si el efectivo contado difiere del saldo esperado.
- **Motivo:** Mantener evidencia auditable del conteo físico y garantizar que el detalle, el reporte y el cierre no queden parcialmente persistidos.

## D-055 — Conteo opcional de apertura Rust

- **Estado:** Implementado.
- **Decisión:** Ofrecer el conteo inicial con las mismas 12 denominaciones que usa el arqueo Z. Cuando el usuario lo activa, validar que la suma sea igual al fondo declarado y persistir las líneas junto con la apertura, movimiento de efectivo y auditoría en una sola transacción; conservar la opción de abrir sin desglose.
- **Motivo:** Mantener consistencia del fondo físico con la caja y compatibilidad con aperturas anteriores que no capturaron denominaciones.

## D-056 — Administración de usuarios en el port Rust

- **Estado:** Implementado parcialmente; QA visual pendiente.
- **Decisión:** Permitir a ADMIN buscar, crear, editar, cambiar roles, desactivar/reactivar y restablecer contraseñas en Rust. Reutilizar el formato PBKDF2 de Java, registrar cada cambio en `user_admin_audit` en la misma transacción y proteger tanto al último ADMIN activo como a la cuenta ADMIN que opera.
- **Motivo:** Portar la gestión de cuentas sin perder autenticación compatible, trazabilidad ni recuperación de acceso.

## D-057 — Devoluciones transaccionales en el port Rust

- **Estado:** Implementado parcialmente; comprobante imprimible pendiente.
- **Decisión:** Calcular reembolsos desde el saldo original por renglón, limitar cantidades devueltas a lo vendido y permitir reintegro o descarte. Persistir cabecera/renglones y, cuando corresponde, ledger de inventario o reembolso de efectivo, dentro de una sola transacción. Reembolso de tarjeta/transferencia no modifica el cajón; el de efectivo requiere turno y saldo suficientes.
- **Motivo:** Preservar historial inmutable, inventario correcto y conciliación de caja para devoluciones parciales y completas.

## D-058 — Ticket HTML local desde el historial Rust

- **Estado:** Implementado parcialmente para ventas y devoluciones; quedan pendientes los reportes configurables y otras opciones.
- **Decisión:** Exportar tickets HTML imprimibles desde el historial con snapshots y renglones persistidos en SQLite. Aplicar datos y presentación de `app_setting`; incrustar solo logos PNG/JPG bajo `images/business/`, confinados a la raíz de datos canónica y limitados a 8 MiB; sanear nombres de archivo y escapar valores textuales. CAJERO solo puede exportar devoluciones vinculadas a su venta o registradas por su usuario.
- **Motivo:** Habilitar reimpresión y comprobantes fieles al historial sin alterar ventas ni depender de una impresora instalada.

## D-059 — CSV de ventas recientes en el port Rust

- **Estado:** Implementado parcialmente; filtro por fecha y CSV de hasta 500 filas, sin catálogo general de reportes ni PDF.
- **Decisión:** Permitir fechas ISO gregorianas opcionales y rango inclusivo en historial y exportación. Exportar columnas básicas de ventas completadas con BOM UTF-8, celdas CSV escapadas y mitigación de fórmulas. CAJERO consulta/exporta solo sus ventas; ADMIN/ENCARGADO tienen alcance global. Crear archivo nuevo bajo `data/reports/`.
- **Motivo:** Dar acceso inmediato a datos persistidos en una hoja de cálculo sin introducir un runtime de reportes pesado en Rust.

## D-060 — Resumen Rust de ventas por método de pago

- **Estado:** Implementado parcialmente en el historial.
- **Decisión:** Agrupar venta completada por clasificación persistida (`CASH`, `CARD`, `TRANSFER`, `MIXED`) y mostrar operaciones, unidades, promedio, total y participación sobre venta neta. Aplicar mismo rango inclusivo de fechas y alcance por rol que el historial.
- **Motivo:** Portar una definición de reporte Java comprobada sobre SQLite sin duplicar reglas de periodo ni desglosar artificialmente un pago mixto.

## D-061 — Reporte diario Rust por rango y rol

- **Estado:** Implementado en el historial.
- **Decisión:** Agrupar ventas completadas por fecha local (`date(sold_at)`) y mostrar operaciones, unidades, promedio e importe; compartir validación del periodo y alcance de identidad con el historial.
- **Motivo:** Portar `DAILY_SALES` de Java con cálculos SQLite, sin cargar todas las líneas a la interfaz ni ampliar datos visibles a CAJERO.

## D-062 — Login Rust y resolución estable de la base predeterminada

- **Estado:** Corregido; falta validar interacción en escritorio del usuario.
- **Decisión:** Resolver la base predeterminada desde el directorio de compilación del cliente para que no cambie según el directorio de trabajo; conservar `BIENESTARPOS_DB` como override. En login, permitir Enter y mostrar mensajes de error.
- **Motivo:** Evitar autenticación contra una base vacía creada en otra carpeta y hacer visibles credenciales inválidas o errores de esquema/conexión.
