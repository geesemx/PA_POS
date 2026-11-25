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
- [x] Implementar cobro en efectivo, validación de pago y cálculo de cambio; dejar contrato extensible para otros métodos.
- [x] Completar venta con transacción JDBC: venta, detalles, pago, stock y movimiento de inventario con rollback.
- [x] Prevenir reintento duplicado mediante clave de idempotencia y proteger doble clic en la interfaz.
- [x] Crear vista previa del ticket y exportación HTML imprimible.
- [x] Implementar atajos de teclado F2, F4, Escape y Delete.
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
- [x] Añadir 13 JRXML organizados en Inventario, Ventas, Devoluciones y Resumen ejecutivo.
- [x] Crear 13 consultas SQLite reales externas a las plantillas, ejecutadas con `PreparedStatement` y filtros parametrizados.
- [x] Implementar inventario general/por categoría/por subcategoría/bajo stock; ventas diarias/por periodo/por categoría/más vendidos.
- [x] Implementar devoluciones por periodo/productos devueltos; ingresos por periodo/comparativo mensual/estadísticas generales.
- [x] Añadir logo tipográfico, título, periodo, fecha de generación, totales cuando aplican, pie/paginado y estado vacío.
- [x] Crear módulo JavaFX con selección, filtros, generación asíncrona, vista previa integrada y exportación PDF.
- [x] Compilar/llenar los 13 diseños y probar filtros JDBC, páginas PNG de vista previa y archivos PDF.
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

## Etapas funcionales — Pendientes de prompts específicos

- [ ] Base MVC y navegación de escritorio.
- [ ] Inicio de sesión, hash de contraseñas, roles y permisos.
- [ ] Dashboard administrativo.
- [ ] Catálogo: productos, 20 categorías, subcategorías, búsqueda, imágenes y 400 productos.
- [ ] Inventario, ajustes y movimientos con historial.
- [x] Punto de venta, carrito, lector/código de barras, cobro en efectivo y cambio.
- [x] Emisión y vista previa de tickets, exportación HTML y prevención de duplicados.
- [x] Consulta de historial de ventas con detalles y reimpresión de ticket.
- [x] Devoluciones parciales/completas con consistencia transaccional e historial.
- [ ] Reportes con JasperReports y exportación PDF.
- [x] Reportes con JasperReports (13 diseños) y exportación PDF.
- [ ] Análisis de ventas y recomendaciones de reabastecimiento sustentados en datos persistidos.
- [ ] UML y documentación académica.
- [ ] Conversión de un módulo Java a Rust y verificación de equivalencia.
- [ ] Revisión integral de seguridad, calidad, pruebas e integración.

## Registro de verificación

Por cada etapa, anotar comandos ejecutados, resultado y limitaciones en `docs/PROGRESS.md`. No marcar elementos completos por haber escrito código solamente.
