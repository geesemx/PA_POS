# BienestarPOS

Aplicación de escritorio JavaFX para una tienda de abarrotes mexicana. Incluye infraestructura Maven, acceso seguro, catálogo, inventario y punto de venta.

## Migración nativa a Rust

La rama `rust` inicia el port de la aplicación de escritorio a Rust. El cliente nuevo vive en `rust/bienestar_pos/`, conserva SQLite como formato de datos y se conecta por defecto a `data/bienestarpos.db`. Esta migración está en curso: permite inicio de sesión PBKDF2 y administración auditada de usuarios, Dashboard, administración de productos y clasificaciones, inventario, caja con denominaciones, carrito exacto, checkout en efectivo/tarjeta/mixto, devoluciones parciales con reintegro/descarte y reembolso por método, tickets HTML de ventas/devoluciones y resúmenes de ventas por día y método de pago, y CSV de hasta 500 ventas recientes o filtradas por periodo con alcance por rol. Selector/vista previa de imágenes de producto, catálogo de reportes, PDF, analítica y otros módulos siguen pendientes; Java sigue siendo la aplicación completa hasta alcanzar paridad.

```bash
cargo run --manifest-path rust/Cargo.toml -p bienestar_pos
cargo test --manifest-path rust/Cargo.toml
```

El cliente Rust encuentra por defecto `data/bienestarpos.db` dentro del repositorio, independientemente de la carpeta actual desde la que se ejecute. Para usar otra base, define `BIENESTARPOS_DB=/ruta/a/bienestarpos.db` antes de ejecutar. La base debe estar inicializada con el esquema actual; la primera creación/migración del esquema todavía no está portada. Consulta el [estado de la migración](docs/PROGRESS.md).

La [documentación académica y especificación de requisitos](docs/documentacion_academica/README.md) describe el estado real del sistema, criterios de aceptación y evidencia, siguiendo como referencia ISO/IEC/IEEE 29148 e ISO/IEC 25010. No implica certificación ISO ni sustituye el levantamiento con el negocio.

Consulta el [manual de usuario](docs/manual_usuario.md) para instrucciones de operación y el [plan UX](docs/ux/README.md) para el protocolo y los formatos de evaluación. El plan UX todavía no contiene resultados de participantes.

## Requisitos

- JDK 21 o superior (verificado en este entorno con OpenJDK 25.0.5).
- Maven 3.9 o superior (verificado con Maven 3.9.11).
- Entorno gráfico con display accesible para abrir la ventana JavaFX.

## Compilar y probar

```bash
mvn test
```

Las pruebas se separan por etiquetas JUnit: `mvn -Punit-tests test` ejecuta pruebas unitarias y `mvn -Pintegration-tests test` ejecuta pruebas de integración con SQLite temporal. Todas usan la suite completa con `mvn test`.

## Ejecutar

```bash
mvn javafx:run
```

La base SQLite se crea automáticamente en `data/bienestarpos.db` al iniciar. Para usar otra ubicación:

```bash
mvn javafx:run -Dbienestarpos.db.path=/ruta/a/bienestarpos.db
```

En el arranque, `Main` ejecuta `CatalogSeed`, que agrega idempotentemente las 20 categorías, 40 subcategorías y 400 productos base. Las filas del seed usan códigos `CAT9A-*`; las claves estables evitan duplicados y las filas existentes se conservan al reejecutar. Para regenerar/aplicar el seed, vuelve a iniciar la aplicación con la misma base. Los precios son valores de referencia en MXN, no cotizaciones de proveedor. Las existencias iniciales forman parte del catálogo de muestra.

El seed genera 20 ilustraciones PNG locales en `data/images/catalog/`, una por categoría, y asigna una ruta relativa compartida a los productos de esa categoría. Son ilustraciones genéricas compartidas, no fotografías únicas por producto. Se regeneran de forma determinista al iniciar, no requieren internet y la ruta de datos se puede reubicar con `-Dbienestarpos.data.dir=/ruta/a/data`. El selector de imágenes del catálogo guarda imágenes elegidas por el usuario en `data/images/products/`; una ruta faltante o inválida muestra el recurso local de respaldo (y conserva la pantalla operativa). En la interfaz POS actual no se muestran imágenes; la venta no depende de ellas.

En la primera ejecución, la aplicación pide crear el administrador inicial. No hay credenciales predeterminadas. La contraseña se guarda con PBKDF2-HMAC-SHA256. Las operaciones de inventario guardan el ID del usuario autenticado.

El inventario permite entradas, salidas, ajustes positivos/negativos, consultas y filtros de movimientos. Una transacción actualiza el producto y registra el movimiento; las existencias no pueden quedar negativas. Los movimientos son inmutables y no se borran.

El POS busca productos por nombre, código interno o código de barras. Los lectores USB que emulan teclado pueden escanear en el campo de código de barras y terminar con Enter. El carrito une escaneos repetidos, permite editar cantidad y descuento, y calcula importes con `BigDecimal`. El checkout solo habilita efectivo: venta, detalle, pago, actualización de stock y movimiento `SALE` se confirman juntos; ante error se ejecuta rollback. Los intentos usan una clave de idempotencia para evitar ventas duplicadas.

La política inicial no agrega ni desglosa impuestos: el precio de venta del catálogo es el importe comercial cobrado. Esto no define obligaciones fiscales; el modo queda configurado como `tax_mode=NONE` hasta que se especifique una política. El ticket tiene vista previa y se puede exportar como HTML imprimible (80 mm) desde el propio POS.

Atajos del POS: **F2** enfoca búsqueda, **F4** inicia el cobro, **Delete** elimina la línea seleccionada y **Escape** cancela una venta con confirmación o cierra el diálogo activo.

El menú **Ventas** consulta operaciones por folio, cajero, fechas y forma de pago; permite revisar e imprimir el ticket con la impresora configurada o exportarlo como HTML para reimpresión desde el navegador. Desde **Devoluciones** se busca la venta original, se agregan productos/cantidades pendientes, se indica el motivo y se elige si cada artículo se reintegra o se descarta. La confirmación registra usuario, fecha, folio relacionado y comprobante. Todo queda asociado a la venta original sin editarla. Solo los artículos aceptados para reintegro aumentan existencias y generan movimiento `RETURN`; los descartados quedan auditados en la devolución sin volver a stock.

El módulo **Reportes** ofrece 16 definiciones JasperReports sobre inventario, ventas (incluye cortes por cajero y método de pago), devoluciones e indicadores ejecutivos. Las consultas SQL usan JDBC parametrizado; se filtra por fechas, categoría, subcategoría, usuario, producto y método de pago según aplique. La vista previa JavaFX incluye gráficas alimentadas con resultados reales para ventas diarias, categorías, productos, cajeros y métodos de pago. Se puede exportar a PDF o CSV UTF-8. Los JRXML están en `src/main/resources/reports/` y las consultas SQL correspondientes en `src/main/resources/reports/sql/`. No se calcula utilidad histórica porque las líneas de venta no guardan costos históricos. Los reportes de categoría usan la clasificación actual del producto, porque las ventas previas no guardaron una instantánea: los reportes agrupados suman solo las líneas coincidentes, y los reportes por folio/día muestran la venta completa si contiene productos de esa categoría. Los detalles y limitaciones se documentan en `docs/reportes.md`.

El módulo **Análisis inteligente** es local y usa datos persistidos de ventas, devoluciones, productos y existencias. Permite seleccionar periodo, revisar ventas netas, tendencia diaria, productos con mayor movimiento, baja rotación, agotados y mínimos. Para un periodo completo, calcula consumo diario como unidades vendidas/días, cobertura como existencia/consumo diario y sugerencia como `ceil(max(stock mínimo, consumo diario × 14 días) - existencia)`. Si no se delimita un periodo, no extrapola demanda: usa el mínimo configurado y marca datos limitados. El intervalo menor de 14 días se identifica como historial limitado; una venta nula dentro de un periodo se informa como cero observado, sin inferir que el producto nunca se vende. No es predicción infalible y no considera tiempo del proveedor, empaques, caducidad, estacionalidad ni pedidos en tránsito. El resumen local es un cálculo estadístico; cualquier futura generación externa de texto con IA será opcional, separada, claramente identificada y no necesaria para el POS. El módulo actual no envía información a terceros. Un proveedor futuro deberá configurarse explícitamente, recibir datos agregados mínimos y obtener su clave desde un almacén seguro del sistema; no se guardarán claves en código o SQLite.

**Configuración** permite al administrador guardar datos del negocio, logotipo local, confirmaciones del POS, opciones de tickets y alertas, además de consultar el estado SQLite y generar respaldos con el mecanismo online backup de SQLite. La ruta de base de datos permanece fija durante la sesión y la restauración no está disponible. Detalle y restricciones en [docs/configuracion.md](docs/configuracion.md).

Las pruebas validan esquema SQLite, autenticación, CRUD de catálogo, inventario, operaciones transaccionales/idempotentes del POS, historial de ventas, devoluciones y rollback, las 16 definiciones Jasper/consultas, filtros, renderizado PNG de vista previa, exportación PDF/CSV, cálculos de carrito, comprobantes y recursos FXML/CSS. La carga visual JavaFX requiere un display accesible.

## Conexión JDBC

No se encontraron clases de conexión del profesor en el checkout. `DatabaseConnection` y `DatabaseConfig` forman la integración provisional aislada de SQLite. Se puede adaptar en esos puntos cuando se proporcionen las clases oficiales.

## Estructura

El código se organiza en `mx.com.bienestarpos` por configuración, modelo, DAO, servicio, controlador, utilidades, interfaces y excepciones. Los recursos JavaFX están en `src/main/resources/fxml` y `css`; carpetas para imágenes, iconos y reportes se reservan para etapas posteriores.
