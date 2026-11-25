# BienestarPOS

Aplicación de escritorio JavaFX para una tienda de abarrotes mexicana. La etapa 1 incluye infraestructura Maven, navegación, acceso visual, persistencia SQLite inicial y documentación.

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

Las pruebas validan el esquema SQLite, la persistencia transaccional de inventario, el hash de contraseña y la estructura XML/presencia de recursos FXML/CSS. La carga visual JavaFX requiere un display accesible.

## Conexión JDBC

No se encontraron clases de conexión del profesor en el checkout. `DatabaseConnection` y `DatabaseConfig` forman la integración provisional aislada de SQLite. Se puede adaptar en esos puntos cuando se proporcionen las clases oficiales.

## Estructura

El código se organiza en `mx.com.bienestarpos` por configuración, modelo, DAO, servicio, controlador, utilidades, interfaces y excepciones. Los recursos JavaFX están en `src/main/resources/fxml` y `css`; carpetas para imágenes, iconos y reportes se reservan para etapas posteriores.
