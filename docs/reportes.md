# Módulo de reportes

## Informes disponibles

El módulo consulta SQLite mediante `SqliteReportDao`, SQL versionado como recursos y `PreparedStatement`. `ReportService` valida filtros, llena una plantilla JasperReports y ofrece la misma colección de filas para CSV.

| Grupo | Informes |
| --- | --- |
| Inventario | Inventario general, por categoría, por subcategoría y bajo stock (incluye agotados porque stock cero satisface el mínimo individual). |
| Ventas | Ventas detalladas por periodo, resumen diario, por categoría, productos más vendidos, por cajero y por método de pago. |
| Devoluciones | Resumen por fecha/usuario, productos devueltos por artículo/disposición y detalle con folio de devolución y folio de venta original. |
| Ejecutivo | Ingresos netos por periodo, comparativo mensual y estadísticas generales. |

Las consultas de ventas solo consideran ventas `COMPLETED`. El resumen diario reporta operaciones, promedio de venta, unidades y total. Los cortes de categoría y forma de pago presentan participación sobre el conjunto filtrado. Los cortes de cajero y método de pago informan número de ventas, total y promedio; también incluyen unidades.

## Filtros

La vista permite fecha inicial/final, categoría, subcategoría dependiente de categoría, usuario/cajero, producto y método de pago. Los filtros de producto y método se enlazan como parámetros a consultas pertinentes; el método de pago se deshabilita en reportes de inventario. El límite de resultados aplica a productos más vendidos. Las fechas se validan; la ausencia de filas se muestra sin fabricar datos.

Cuando un reporte por folio se filtra por producto, incluye las operaciones que contienen ese artículo y conserva el total de la operación completa. El reporte por cajero agrega operaciones completas; las unidades se limitan a las líneas que coinciden con producto/categoría/subcategoría.

## Visualización y exportación

La vista previa integrada muestra las páginas Jasper como imágenes JavaFX y mantiene el PDF paginado. Los PDF toman el nombre del negocio de `app_setting` y usan una marca local por defecto. Cuando existen filas, agrega una gráfica JavaFX de datos reales para ventas diarias, categorías, productos más vendidos, cajeros y métodos de pago. Gráficas de ventas/cortes usan importe MXN; productos más vendidos usa unidades.

PDF se genera con JasperReports y se puede imprimir desde un visor externo. CSV descarga las filas del mismo reporte con encabezados, UTF-8 con BOM, CRLF, escape de comillas y comas, y números decimales sin formato de moneda para conservar su lectura en hojas de cálculo. La selección de ruta se hace mediante el diálogo de guardar de JavaFX. Excel nativo no se implementa; CSV cubre la exportación tabular sin añadir otra dependencia.

## Cálculos y límites de los datos

- Los ingresos netos de los informes ejecutivos son ventas brutas menos reembolsos registrados durante el mismo periodo. Se denominan ingresos/netos, no utilidad.
- El esquema guarda `purchase_price` actual en producto, pero no registra costo histórico por línea vendida. Por eso no se calcula ganancia/utilidad histórica.
- Las líneas de venta conservan código, nombre, precio, descuentos y total, pero no snapshot de categoría/subcategoría. Los informes agrupados por categoría usan la clasificación actual del producto. Un filtro de categoría en un reporte por folio/día incluye la operación completa cuando alguna de sus líneas coincide; los reportes agrupados suman las líneas coincidentes.
- El reporte de inventario calcula valor a precio de venta actual (`stock × sale_price`); es valor comercial de existencias, no costo de inventario ni utilidad. El detalle muestra precios actuales del catálogo cuando están disponibles.
- Los métodos válidos de la base actual son efectivo, tarjeta y transferencia. El reporte agrupa los valores efectivamente persistidos; no crea métodos adicionales.
- El reporte de devolución por periodo es agregado; el informe de detalle adicional expone folios y motivo. No se cambia el historial fuente.

## Pruebas

`ReportServiceTest` usa una base SQLite aislada bajo `@TempDir`, inserta datos mediante los módulos de catálogo, inventario, venta y devolución, y verifica filtros, compilación/llenado Jasper, renderizado PNG, PDF, agregaciones por cajero/pago/día, participación y CSV. La prueba recorre cada definición de reporte. No abre ni modifica la base local del usuario.

La vista FXML puede validarse estructuralmente en headless. La interacción visual con diálogos JavaFX y la impresión física quedan pendientes de un escritorio con display e impresora disponibles.

## Diagnóstico del error de generación

El mensaje genérico anterior provenía del envoltorio de `ReportService` y no registraba la excepción original, por lo que el mensaje mostrado no permitía distinguir SQL, conexión, configuración, compilación JRXML o llenado Jasper. Se añadieron registros `SEVERE` con stack trace y metadatos del informe, ruta de SQL/plantilla, filtros, filas y parámetros; el controlador registra además el fallo de la tarea JavaFX. El mensaje de interfaz sigue siendo breve.

La causa del error JRXML fue la combinación del compilador JDK predeterminado de JasperReports y el lanzamiento modular JPMS: Jasper calcula su classpath desde `java.class.path`, que no contiene los módulos de Jasper cuando la aplicación se inicia por `module-path`; por eso el código de expresión generado no encontraba `JREvaluator`, `JRFillParameter` y `JRFillVariable`. JasperReports 7.1.1 además separa el compilador JDT de `jasperreports-core`. La solución alinea `jasperreports-jdt` con 7.1.1, usa su ECJ transitivo y compila explícitamente con `JRJdtCompiler` tras cargar el JRXML. `module-info.java` declara el compilador y los módulos que Jasper 7 carga reflectivamente o utiliza desde sus extensiones (incluidos Commons Logging/Collections, Jackson y BeanUtils); mantener solo el módulo core en el grafo producía `NoClassDefFoundError` durante la inicialización de Jasper en el smoke test modular.

El segundo error se debía a que `analytics.fxml` asignaba texto literal a `TableView.placeholder`, cuya propiedad requiere un `Node`. Ahora contiene un `Label` dentro del elemento `<placeholder>` y conserva el mensaje de catálogo vacío.

Verificación de la corrección: `mvn clean test` — BUILD SUCCESS, 75 pruebas, 0 fallas/errores/omisiones. Además, se ejecutó un smoke test en un grafo JPMS real contra `data/bienestarpos.db` (solo consultas), compilando y llenando los 16 JRXML y exportando cada uno a PDF y CSV; Inventario general produjo 400 filas y 24 páginas, y stock bajo 151 filas y 9 páginas. La salida incluyó inventarios, ventas, devoluciones y ejecutivos. `FxmlResourcesTest` comprueba que el placeholder sea un `Label` y que el texto se conserve; el entorno no cuenta con display para afirmar una prueba visual JavaFX. No se usan `.jasper` compilados: el resultado sigue en caché de memoria.
