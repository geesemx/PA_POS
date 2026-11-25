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

Las pruebas validan esquema SQLite, autenticación, CRUD de catálogo, inventario, operaciones transaccionales/idempotentes del POS, rollback, cálculos de carrito y estructura XML/presencia de recursos FXML/CSS. La carga visual JavaFX requiere un display accesible.

## Conexión JDBC

No se encontraron clases de conexión del profesor en el checkout. `DatabaseConnection` y `DatabaseConfig` forman la integración provisional aislada de SQLite. Se puede adaptar en esos puntos cuando se proporcionen las clases oficiales.

## Estructura

El código se organiza en `mx.com.bienestarpos` por configuración, modelo, DAO, servicio, controlador, utilidades, interfaces y excepciones. Los recursos JavaFX están en `src/main/resources/fxml` y `css`; carpetas para imágenes, iconos y reportes se reservan para etapas posteriores.
