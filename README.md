# BienestarPOS

Aplicación de escritorio JavaFX para una tienda de abarrotes mexicana. Incluye infraestructura Maven, acceso seguro, catálogo, inventario y punto de venta.

## Requisitos

- JDK 21 o superior (verificado en este entorno con OpenJDK 25.0.5).
- Maven 3.9 o superior (verificado con Maven 3.9.11).
- Entorno gráfico con display accesible para abrir la ventana JavaFX.

## Compilar y probar

```bash
mvn test
```

## Ejecutar

```bash
mvn javafx:run
```

La base SQLite se crea automáticamente en `data/bienestarpos.db` al iniciar. Para usar otra ubicación:

```bash
mvn javafx:run -Dbienestarpos.db.path=/ruta/a/bienestarpos.db
```

El catálogo almacena imágenes en `data/images/products/`. Para reubicar la carpeta de datos completa puede configurarse `-Dbienestarpos.data.dir=/ruta/a/data`.

En la primera ejecución, la aplicación pide crear el administrador inicial. No hay credenciales predeterminadas. La contraseña se guarda con PBKDF2-HMAC-SHA256. Las operaciones de inventario guardan el ID del usuario autenticado.

El inventario permite entradas, salidas, ajustes positivos/negativos, consultas y filtros de movimientos. Una transacción actualiza el producto y registra el movimiento; las existencias no pueden quedar negativas. Los movimientos son inmutables y no se borran.

El POS busca productos por nombre, código interno o código de barras. Los lectores USB que emulan teclado pueden escanear en el campo de código de barras y terminar con Enter. El carrito une escaneos repetidos, permite editar cantidad y descuento, y calcula importes con `BigDecimal`. El checkout solo habilita efectivo: venta, detalle, pago, actualización de stock y movimiento `SALE` se confirman juntos; ante error se ejecuta rollback. Los intentos usan una clave de idempotencia para evitar ventas duplicadas.

La política inicial no agrega ni desglosa impuestos: el precio de venta del catálogo es el importe comercial cobrado. Esto no define obligaciones fiscales; el modo queda configurado como `tax_mode=NONE` hasta que se especifique una política. El ticket tiene vista previa y se puede exportar como HTML imprimible (80 mm) desde el propio POS.

Atajos del POS: **F2** enfoca búsqueda, **F4** inicia el cobro, **Delete** elimina la línea seleccionada y **Escape** cancela una venta con confirmación o cierra el diálogo activo.

El menú **Ventas** consulta operaciones por folio, cajero, fechas y forma de pago; permite revisar e imprimir el ticket con la impresora configurada o exportarlo como HTML para reimpresión desde el navegador. Desde **Devoluciones** se busca la venta original, se agregan productos/cantidades pendientes, se indica el motivo y se elige si cada artículo se reintegra o se descarta. La confirmación registra usuario, fecha, folio relacionado y comprobante. Todo queda asociado a la venta original sin editarla. Solo los artículos aceptados para reintegro aumentan existencias y generan movimiento `RETURN`; los descartados quedan auditados en la devolución sin volver a stock.

El módulo **Reportes** genera 13 informes JasperReports sobre inventario, ventas, devoluciones e indicadores ejecutivos. Las consultas SQL usan JDBC parametrizado; se pueden filtrar por fecha/periodo, categoría, subcategoría y usuario. La vista previa se presenta dentro de JavaFX y los documentos se pueden exportar a PDF. Los JRXML están en `src/main/resources/reports/` y las consultas SQL correspondientes en `src/main/resources/reports/sql/`. Los reportes de categoría usan la clasificación actual del producto, porque las ventas previas no guardaron una instantánea: los reportes agrupados suman solo las líneas coincidentes, y los reportes por folio/día muestran la venta completa si contiene productos de esa categoría.

El módulo **Análisis inteligente** es local y usa datos persistidos de ventas, devoluciones, productos y existencias. Permite seleccionar periodo, revisar ventas netas, tendencia diaria, productos con mayor movimiento, baja rotación, agotados y mínimos. Para un periodo completo, calcula consumo diario como unidades vendidas/días, cobertura como existencia/consumo diario y sugerencia como `ceil(max(stock mínimo, consumo diario × 14 días) - existencia)`. Si no se delimita un periodo, no extrapola demanda: usa el mínimo configurado y marca datos limitados. El intervalo menor de 14 días se identifica como historial limitado; una venta nula dentro de un periodo se informa como cero observado, sin inferir que el producto nunca se vende. No es predicción infalible y no considera tiempo del proveedor, empaques, caducidad, estacionalidad ni pedidos en tránsito. El resumen local es un cálculo estadístico; cualquier futura generación externa de texto con IA será opcional, separada, claramente identificada y no necesaria para el POS. El módulo actual no envía información a terceros. Un proveedor futuro deberá configurarse explícitamente, recibir datos agregados mínimos y obtener su clave desde un almacén seguro del sistema; no se guardarán claves en código o SQLite.

Las pruebas validan esquema SQLite, autenticación, CRUD de catálogo, inventario, operaciones transaccionales/idempotentes del POS, historial de ventas, devoluciones y rollback, los 13 reportes JRXML/consultas, filtros, renderizado PNG de vista previa, exportación PDF, cálculos de carrito, comprobantes y recursos FXML/CSS. La carga visual JavaFX requiere un display accesible.

## Conexión JDBC

No se encontraron clases de conexión del profesor en el checkout. `DatabaseConnection` y `DatabaseConfig` forman la integración provisional aislada de SQLite. Se puede adaptar en esos puntos cuando se proporcionen las clases oficiales.

## Estructura

El código se organiza en `mx.com.bienestarpos` por configuración, modelo, DAO, servicio, controlador, utilidades, interfaces y excepciones. Los recursos JavaFX están en `src/main/resources/fxml` y `css`; carpetas para imágenes, iconos y reportes se reservan para etapas posteriores.
