# Plan verificable

Este plan registra el alcance académico completo. Las tareas pasan a completadas solo cuando estén implementadas y verificadas en este repositorio.

## Etapa 0 — Base del proyecto

- [x] Inspeccionar el repositorio disponible.
- [x] Añadir las instrucciones permanentes (`AGENTS.md`) y documentos de control.
- [x] Confirmar/crear el proyecto Maven Java 21+ con JavaFX, FXML y CSS.
- [x] Identificar y documentar la conexión del profesor; si no está disponible, preparar integración provisional aislada.
- [x] Definir esquema relacional, configuración JDBC y creación reproducible del esquema inicial.
- [x] Establecer compilación y pruebas JUnit ejecutables.

## Etapa 1 — Fundamentos del POS

- [x] Crear aplicación JavaFX/FXML con pantalla de acceso y layout principal con navegación.
- [x] Crear conexión JDBC SQLite aislada, inicialización de esquema de usuarios/configuración y errores de arranque/navegación.
- [x] Configurar compilación Maven y pruebas de esquema, hash y recursos FXML.
- [ ] Verificar carga real de controles JavaFX en display gráfico accesible.
- [x] Proveer alta inicial de una cuenta segura para permitir iniciar sesión (implementada durante etapa 4 para atribución de movimientos).

## Etapa 2 — Diseño UX/UI y Dashboard

- [x] Rediseñar layout principal y sidebar con navegación para los once módulos solicitados.
- [x] Mostrar estados pendientes para secciones aún no implementadas.
- [x] Crear tarjetas de métricas, gráfico, tablas y alertas con estados vacíos reales.
- [x] Centralizar estilos CSS y mantener vistas/controladores/servicio separados.
- [x] Verificar compilación y coherencia de recursos/controladores.
- [ ] Realizar QA visual de la aplicación en entorno gráfico accesible.

## Etapa 3 — Gestión de productos

- [x] Persistir productos, categorías y subcategorías mediante JDBC y restricciones SQLite.
- [x] Implementar DAO, modelos y servicios con validaciones de campos y asociación entre categoría/subcategoría.
- [x] Implementar búsqueda por nombre/código/barcode, filtro de categoría, orden y consulta detallada.
- [x] Implementar altas, edición y bajas lógicas de productos y clasificaciones.
- [x] Implementar selector, vista previa, imagen predeterminada y almacenamiento local controlado.
- [x] Conectar navegación e interfaz FXML de catálogo.
- [x] Ejecutar pruebas JDBC/servicio/imagen y compilación.
- [ ] Realizar QA visual de formularios JavaFX en escritorio con display accesible.

## Etapa 4 — Gestión de inventario

- [x] Consultar existencias con búsqueda, filtros y alertas de bajo stock/agotados.
- [x] Registrar entradas, salidas y ajustes positivos/negativos con motivo, referencia y usuario responsable.
- [x] Actualizar existencias y crear movimientos en la misma transacción JDBC.
- [x] Conservar historial inmutable con filtros y consulta de detalle.
- [x] Bloquear existencias negativas y modificaciones de stock desde el catálogo.
- [x] Añadir configuración segura del primer administrador para habilitar sesión responsable.
- [x] Ejecutar pruebas transaccionales y compilación.
- [ ] Realizar QA visual JavaFX en un escritorio con display accesible.

## Etapa 5 — Punto de venta

- [x] Crear ventas, renglones y pagos con restricciones de unicidad e inmutabilidad.
- [x] Buscar productos reales por nombre, código interno o código de barras y admitir escáner USB tipo teclado.
- [x] Implementar carrito con líneas fusionadas, cantidades, descuentos y cálculos BigDecimal.
- [x] Implementar cobro en efectivo, tarjeta y mixto, validación de asignaciones y cambio; persistir referencia de tarjeta y registrar solo efectivo neto en caja (2026-11-29; migración esquema 11).
- [x] Completar venta con transacción JDBC: venta, detalles, pago, stock y movimiento de inventario con rollback.
- [x] Prevenir reintento duplicado mediante clave de idempotencia y proteger doble clic en la interfaz.
- [x] Crear vista previa del ticket y exportación HTML imprimible.
- [x] Implementar atajos de teclado para búsqueda/cobro, Escape y Delete (F2 buscar y F12 cobro en el rediseño del 2026-11-29; F6–F9 acciones de caja).
- [x] Ejecutar pruebas de carrito, persistencia, idempotencia, rollback, existencias, cobro y recursos FXML.
- [ ] Realizar QA visual JavaFX en escritorio con display accesible.

## Etapa 6 — Historial y devoluciones

- [x] Consultar ventas por folio/cajero, intervalo de fechas y forma de pago.
- [x] Consultar el detalle persistido, artículos, importes, cajero, fecha y pago; abrir y reimprimir/exportar tickets.
- [x] Registrar devoluciones parciales y completas relacionadas con la venta y renglones originales.
- [x] Validar usuario, motivo, cantidades, saldo pendiente y duplicados por producto.
- [x] Permitir reintegro o descarte por renglón; registrar movimiento `RETURN` solo para artículos reintegrados.
- [x] Completar cabecera, renglones, reembolso, stock y movimientos en transacción JDBC con rollback.
- [x] Conservar ventas, devoluciones y movimientos como registros inmutables.
- [x] Mostrar historial de devoluciones y comprobantes imprimibles/exportables.
- [x] Ejecutar pruebas de búsqueda, devoluciones parciales/completas, saldos, rollback y recursos FXML.
- [ ] Realizar QA visual JavaFX en escritorio con display accesible.

## Etapa 7 — JasperReports

- [x] Integrar JasperReports 7.1.1 y el exporter PDF oficial.
- [x] Añadir 16 definiciones Jasper organizadas en Inventario, Ventas, Devoluciones y Resumen ejecutivo.
- [x] Crear consultas SQLite reales externas a las plantillas, ejecutadas con `PreparedStatement` y filtros parametrizados.
- [x] Implementar inventario general/por categoría/por subcategoría/bajo stock; ventas diarias/por periodo/por categoría/más vendidos/por cajero/por método de pago.
- [x] Implementar devoluciones por periodo, productos devueltos y detalle por folio; ingresos por periodo/comparativo mensual/estadísticas generales.
- [x] Añadir logo tipográfico, título, periodo, fecha de generación, totales cuando aplican, pie/paginado y estado vacío.
- [x] Crear módulo JavaFX con selección, filtros por fecha/categoría/subcategoría/cajero/producto/método de pago, limpieza, generación asíncrona, vista previa, gráficas reales y exportación PDF/CSV.
- [x] Probar consultas, agregaciones, filtros JDBC, páginas PNG de vista previa, archivos PDF y CSV.
- [x] Registrar con stack trace el contexto de fallos de consulta, conexión, plantilla, parámetros, llenado y exportación.
- [x] Corregir compilación JRXML en JPMS con JDT/ECJ alineados y validar los 16 informes en un smoke modular con salida PDF/CSV.
- [x] Corregir `TableView.placeholder` de Analytics para conservar el mensaje como `Label`/`Node` JavaFX válido.
- [ ] Realizar QA visual JavaFX en escritorio con display accesible.

## Etapa 8 — Análisis inteligente

- [x] Consultar ventas reales, devoluciones, existencias, mínimos y ventas por producto usando JDBC parametrizado.
- [x] Analizar ventas por periodo, tendencias, ranking por cantidad, rotación, agotados y bajo stock.
- [x] Calcular cobertura/sugerencia de reabastecimiento con periodo completo y mostrar claramente datos limitados si no existe historial suficiente.
- [x] Crear panel JavaFX con indicadores, gráfica, resumen, filtros por periodo y tabla de recomendaciones.
- [x] Mantener el análisis local funcional sin API externa o claves.
- [x] Documentar arquitectura opcional para proveedor externo, privacidad, límites y diferencias con estadística local.
- [x] Ejecutar pruebas y compilación de etapa.
- [ ] Realizar QA visual JavaFX en escritorio con display accesible.

## Etapa 9A — Catálogo de datos

- [x] Agregar 20 categorías solicitadas con al menos dos subcategorías cada una.
- [x] Sembrar 400 productos coherentes (20 por categoría) con precios de referencia MXN, códigos estables, barras, unidades y stock.
- [x] Integrar carga reproducible en el inicializador SQLite existente, en transacción e idempotente sin sobrescribir filas existentes.
- [x] Ejecutar pruebas de integridad/idempotencia y compilación final.

## Etapa 9 — Catálogo, pruebas y documentación

- [x] 9A: catálogo semilla reproducible: 20 categorías, al menos 40 subcategorías y 400 productos integrados con SQLite.
- [x] 9B: imágenes locales asociadas con productos (20 ilustraciones compartidas por categoría, con respaldo local).
- [x] 9C: pruebas unitarias e integración separadas; cobertura de persistencia, inventario, ventas, devoluciones, reportes y análisis.
- [x] 9D: requisitos RF/RNF, contexto, arquitectura, tecnología, datos, interfaces, seguridad, calidad, validación y plantilla de levantamiento; referencias ISO documentales sin afirmar certificación.
- [x] 9E: casos de uso, clases, arquitectura MVC, actividades y secuencias Mermaid organizadas por tipo; nombres cotejados con código y límites anotados.
- [x] 9F: manual de usuario alineado al código real; protocolo UX para al menos tres participantes, ocho tareas y formatos vacíos de evidencia.
- [ ] Ejecutar sesiones UX con participantes reales y documentar resultados observados (actividad posterior; no se inventan como entregable documental).
- [x] Control de caja por turno con cortes X/Z y persistencia SQLite (etapa 10; QA gráfico físico pendiente).
- [x] Exigir apertura/reanudación del turno propio al iniciar sesión y validar pertenencia del turno durante el checkout (2026-11-29; prueba de venta ajena y QA visual pendiente).
- [x] Rediseñar la pantalla operativa para priorizar carrito/cobro y abrir catálogo visual bajo demanda con reloj y atajos principales (2026-11-29; FXML y suite verificados, QA visual pendiente).
- [x] Reautenticar ADMIN para cambios restringidos del carrito y guardar auditoría inmutable ligada al turno (2026-11-29; prueba de integración añadida, QA visual pendiente).
- [x] Conectar movimientos, consulta, corte X/Z y atajos F6–F9 al POS usando `CashService` (2026-11-29; suite completa pasa, QA visual pendiente).
- [x] Rediseñar la pantalla operativa con encabezado/fecha/reloj, cajero y turno real, carrito a la izquierda y resumen/acciones a la derecha; conectar F2, F12 y accesos gerenciales existentes (2026-11-29; `mvn clean test`, 88 pruebas; QA visual pendiente).
- [x] Hacer la búsqueda modal operable con flechas, Enter y Esc; mostrar código/precio/existencia y bloquear productos sin stock; aceptar SKU o código de barras en escaneo (2026-11-29; suite 88/88, QA visual/teclado pendiente).
- [x] Completar apertura con datos reales, importes rápidos no automáticos y desglose de denominaciones validado/persistido en transacción; migración aditiva esquema 10 (2026-11-29; suite 91/91, QA gráfica pendiente).
- [x] Registrar pagos con tarjeta y mixtos; validar sumas, migrar pagos históricos, mostrar desglose en ticket/historial/reportes y cuadrar caja solo con efectivo neto (2026-11-29; `mvn clean test`: 94 pruebas, 0 fallas/errores).

## Etapas funcionales — Pendientes de prompts específicos

El alcance funcional inicial se resume aquí con su estado vigente; el historial de etapas y verificaciones se conserva arriba.

## Etapa 10 — Control de caja, cortes X y Z

- [x] 10A: analizar arquitectura, ventas, pagos, devoluciones, SQLite, permisos, reportes y riesgos de integración.
- [x] 10B: agregar esquema aditivo de turnos, movimientos, auditoría y reportes X/Z; modelos, DAO y servicio básico de apertura/entradas/retiros/gastos.
- [x] 10C: integrar caja de forma transaccional con ventas y devoluciones; método de reembolso explícito.
- [x] 10D: completar estado de caja, apertura y formularios de movimientos.
- [x] 10E: generar y persistir cortes X históricos reproducibles.
- [x] 10F: arqueo por denominación y cierre Z atómico, con bloqueo de movimientos posteriores.
- [x] 10G: historial, detalle y reportes imprimibles/exportables.
- [x] 10H: pruebas integrales de ventas, reembolsos, cortes, concurrencia e integridad.

- [x] Base MVC y navegación de escritorio; módulos separados por vista/controlador.
- [x] Inicio de sesión, hash, roles ADMIN/ENCARGADO/CAJERO y autorización por servicio; administración de cuentas.
- [x] Dashboard administrativo conectado a métricas SQLite.
- [x] Catálogo: productos, categorías, subcategorías, búsqueda, imágenes y 400 productos de referencia.
- [x] Inventario, ajustes y movimientos con historial.
- [x] Punto de venta, carrito, lector/código de barras, pagos en efectivo/tarjeta/mixtos y cambio.
- [x] Emisión y vista previa de tickets, exportación HTML y prevención de duplicados.
- [x] Consulta de historial de ventas con detalles y reimpresión de ticket.
- [x] Devoluciones parciales/completas con consistencia transaccional e historial.
- [x] Reportes con JasperReports (16 definiciones), exportación PDF/CSV y gráficas basadas en consultas reales.
- [x] Análisis de ventas y recomendaciones de reabastecimiento sustentados en datos persistidos.
- [x] UML y documentación académica; las sesiones UX reales y el levantamiento del negocio siguen pendientes.
- [x] Conversión del motor de cálculo Java a Rust con pruebas propias.
- [x] Revisión de módulos, autorización, pruebas e integración; QA visual JavaFX en escritorio accesible sigue pendiente.

## Registro de verificación

Por cada etapa, anotar comandos ejecutados, resultado y limitaciones en `docs/PROGRESS.md`. No marcar elementos completos por haber escrito código solamente.

## Etapa 11 — Port completo de la aplicación de escritorio a Rust

La migración se desarrolla en la rama `rust`. Se conservará Java hasta tener paridad funcional comprobada contra la base SQLite actual.

- [x] 11A: crear workspace Cargo, cliente de escritorio nativo y conexión a la base SQLite existente.
- [x] 11B: portar verificación de inicio de sesión PBKDF2 compatible, consulta del catálogo y carrito con cálculo exacto.
- [ ] 11C: portar autenticación/sesión completa, roles y permisos para cada operación.
- [ ] 11D: portar administración de usuarios, catálogo CRUD, imágenes, inventario y movimientos.
- [ ] 11E: portar POS completo, pagos, turnos/caja, idempotencia y transacciones/rollback.
- [ ] 11F: portar historial, tickets, devoluciones, reportes, análisis, configuración y respaldo.
- [ ] 11G: migrar las pruebas y documentación, ejecutar paridad/integración sobre SQLite temporal y realizar QA visual.
- [ ] Retirar Maven/Java solo cuando todas las etapas anteriores pasen; no borrar ni alterar la base de datos existente.

Avance verificado dentro de las subetapas:

- [x] 11D-a: alta, edición, baja lógica/reactivación de productos para ADMIN; relaciones a clasificaciones activas y stock inicial cero.
- [x] 11D-b: entradas, salidas y ajustes de inventario protegidos por rol y transacción.
- [x] 11D-c (parcial): CRUD de categorías/subcategorías, validación de productos, baja lógica en cascada transaccional y recuperación explícita de dependencias.
- [x] 11D-c (parcial): lectura/escritura de `image_path` y estado de archivo local en el catálogo Rust, manteniendo rutas relativas Java.
- [ ] 11D-c (pendiente): selector, validación/copiado y vista previa de imágenes; depende de crates gráficos no disponibles offline.
- [x] 11E-a: sesión, caja, cobro efectivo, idempotencia, movimientos y cierre Z básico.
- [x] 11E-b (parcial): efectivo, tarjeta y combinación mixta; persistencia de importes y referencia, caja solo por efectivo neto.
- [x] 11E-b (parcial): arqueo Z por 12 denominaciones, validación de valores/cantidades, persistencia inmutable y snapshot transaccional.
- [x] 11E-b (parcial): desglose opcional de apertura por 12 denominaciones, suma igual al fondo y escritura transaccional.
- [ ] 11E-b (pendiente): permisos especiales de POS y paridad visual del corte.
- [x] 11F-a: Dashboard, ventas/movimientos e historial X/Z.
- [x] 11F-b (parcial): administración de usuarios con alta, edición, roles, baja lógica/reactivación, restablecimiento PBKDF2, auditoría y protección del último ADMIN.
- [x] 11F-b (parcial): devoluciones parciales/repetidas con límites de cantidad, reintegro/descarte, reembolso efectivo/tarjeta/transferencia, saldo de caja, historial y rollback transaccional.
- [x] 11F-b (parcial): exportar ticket HTML imprimible desde el historial con datos persistidos de venta, renglones y pagos.
- [x] 11F-b (parcial): aplicar al ticket Rust preferencias compatibles `app_setting` (marca textual, contacto, RFC, mensaje, ancho de papel, folio/fecha/cajero/productos/descuentos).
- [x] 11F-b (parcial): incrustar logo PNG/JPG local del negocio en ticket HTML, restringiendo la ruta al almacenamiento administrado.
- [x] 11F-b (parcial): exportar comprobante HTML de devolución desde historial con detalle, método/importe, motivo, disposición y control de alcance por CAJERO.
- [x] 11F-b (parcial): filtrar historial por periodo inclusivo, validar fechas y exportar hasta 500 ventas del periodo a CSV UTF-8 con alcance por rol y protección frente a fórmulas.
- [x] 11F-b (parcial): resumir el mismo periodo por método de pago con número de operaciones, unidades, promedio, total y participación.
- [x] 11F-b (parcial): reporte diario del mismo periodo con fecha, operaciones, unidades, promedio e importe.
- [ ] 11F-b (pendiente): reportes PDF/CSV, analítica, configuración general y QA/paridad UX completa.

Faltan paridad completa, migraciones del esquema, pruebas sobre copia temporal de la base actual y QA visual; Java sigue siendo la versión funcional completa.

## Revisión de módulos y navegación — 2026-11-26

- [x] Separar destinos FXML/controladores de Ventas y Devoluciones.
- [x] Conectar Devoluciones a consulta de venta, renglones pendientes, validación, procesamiento transaccional, historial y comprobante ya persistidos.
- [x] Conectar la navegación de Categorías a una pantalla CRUD con búsqueda y gestión de subcategorías.
- [x] Permitir activar categorías/subcategorías respetando estado y relaciones.
- [x] Reemplazar el snapshot vacío de Dashboard por consultas SQLite verificadas.
- [x] Añadir pruebas de navegación/bindings FXML, reactivación del catálogo y datos reales del Dashboard.
- [x] Documentar módulos completos/incompletos y límites de verificación en `docs/REVISION_MODULOS.md`.
- [x] Usuarios: altas, edición, baja lógica/reactivación, restablecimiento de contraseña, auditoría y autorización ADMIN/CAJERO.
- [x] Configuración: preferencias del negocio, ventas/tickets/inventario, estado SQLite y respaldo validado.
- [ ] QA gráfico JavaFX interactivo; el entorno actual no expone un display utilizable.

## Administración de usuarios — 2026-11-26

- [x] Añadir migración aditiva de esquema 6 para nombre/apellidos, auditoría administrativa y snapshot de identidad de cajero en ventas.
- [x] Implementar DAO transaccional, servicio de validación, política central ADMIN/CAJERO y protecciones contra auto desactivación/degradación y pérdida del último administrador.
- [x] Añadir pantalla FXML de administración con búsqueda/filtros, alta/edición, activación, restablecimiento de contraseña y consulta de bitácora.
- [x] Restringir vistas y operaciones de servicio según rol; el cajero conserva POS, lectura del catálogo e historial propio.
- [x] Documentar el módulo, matriz de permisos, migración y límites en `docs/usuarios.md`; actualizar manual, arquitectura, decisiones y progreso.
- [ ] SUPERVISOR no se implementa: el esquema existente solo admite ADMIN/CAJERO y no existe política aprobada para un tercer rol.

## Configuración — 2026-11-26

- [x] Persistir datos del negocio, preferencias de venta/ticket y alertas en `app_setting` existente.
- [x] Restringir configuración administrativa al rol ADMIN y validar formato/longitud de campos.
- [x] Conectar confirmaciones con POS, ajustes de ticket con vista previa/exportación, y alertas configurables con Dashboard.
- [x] Mostrar estado, ruta, tamaño, modificación y versión de SQLite sin ofrecer cambio de ruta.
- [x] Crear respaldo mediante API online backup de SQLite, validar temporal y probar no reemplazo de base activa.
- [x] Gestionar logo local controlado y persistir referencia relativa.
- [x] Probar persistencia, permisos, ticket y respaldo con SQLite temporal; validar FXML estructuralmente.
- [ ] Restauración no implementada; se documenta como capacidad futura, sin control de UI simulado.
- [ ] QA visual con JavaFX requiere un escritorio con display utilizable.
