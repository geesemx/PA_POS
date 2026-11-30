# 02. Arquitectura, tecnologías, datos y seguridad

## 1. Arquitectura general

BienestarPOS es una aplicación de escritorio modular. La vista define presentación en FXML/CSS; controladores JavaFX enlazan acciones de usuario; servicios aplican reglas de negocio y coordinan operaciones; interfaces DAO desacoplan persistencia; implementaciones SQLite usan JDBC; modelos representan datos y resultados.

```text
JavaFX / FXML / CSS
        │ eventos y estado de vista
        ▼
Controller ──► Service ──► interfaces DAO ──► DAO SQLite/JDBC ──► SQLite
                    │                               │
                    └── reglas/validación            └── SQL parametrizado
```

La navegación de vistas se concentra en `NavigationManager` y `MainLayoutController`. `Main` inicializa el esquema y ejecuta el seed. La lógica no debería residir en FXML ni SQL en controladores; esta documentación expresa el diseño visible, no certifica que toda línea cumpla un estándar externo.

## 2. Tecnologías observadas en el proyecto

| Componente | Tecnología/versión declarada | Uso |
|---|---|---|
| Lenguaje | Java, Maven compiler release 21 | Aplicación y pruebas. |
| UI | JavaFX 21.0.7, FXML y CSS | Interfaz de escritorio y navegación. |
| Construcción | Maven; JavaFX Maven Plugin 0.0.8 | Dependencias, compilación, ejecución. |
| Persistencia | SQLite JDBC 3.49.1.0 | Almacenamiento local relacional. |
| Reportes | JasperReports 7.1.1 y módulo PDF | Compilación de JRXML, vista previa renderizada y exportación. |
| Pruebas | JUnit Jupiter 5.11.4 | Pruebas unitarias y de integración. |
| Imágenes | Java ImageIO/AWT para la generación de PNG; JavaFX ImageView en UI | Ilustraciones locales compartidas por categoría y selección local del usuario. |

Versiones tomadas de `pom.xml`; esto no equivale a una matriz de compatibilidad probada en múltiples equipos.

## 3. Modelo de datos implementado

La inicialización actual crea las tablas siguientes (esquema registrado como versión 11 en `app_setting.schema_version`):

| Tabla | Responsabilidad | Integridad relevante |
|---|---|---|
| `app_user` | Cuenta local, hash, nombre visible, rol y estado. | Username único sin distinción de mayúsculas; rol limitado a `ADMIN`/`CAJERO`. |
| `app_setting` | Parámetros sencillos de aplicación, incluida versión de esquema y `tax_mode`. | Clave primaria textual. |
| `category` | Clasificación principal. | Nombre único; estado activo/inactivo. |
| `subcategory` | Clasificación secundaria asociada a categoría. | Única por `(category_id,name)` y clave compuesta para validación cruzada. |
| `product` | Código, barcode opcional, nombre, precios, stock, clasificación, imagen y estado. | Código/barcode únicos, precio de compra no negativo, precio de venta positivo, existencias y mínimo no negativos; relación compuesta categoría/subcategoría. |
| `inventory_movement` | Libro de entradas, salidas, ajustes, ventas y devoluciones. | Cantidad positiva; saldo no negativo; usuario y producto relacionados; triggers rechazan UPDATE/DELETE. |
| `sale` | Cabecera, folio, cajero, totales, estado y clave idempotente. | Folio/clave idempotente únicos; trigger de inmutabilidad. |
| `sale_line` | Artículos vendidos y snapshot de código/nombre/precio/cantidad/descuento. | Cantidad y precio positivos; detalle inmutable. |
| `sale_payment` | Formas y asignaciones de pago de una venta; referencia opcional de tarjeta. | Un resumen por venta; efectivo, tarjeta y transferencia deben sumar el total; migración preserva recibos previos; trigger inmutable. |
| `sale_return` | Comprobante de devolución asociado a venta y usuario. | Motivo de 3–500 caracteres; trigger de inmutabilidad. |
| `sale_return_line` | Renglones/cantidad/disposición y reembolso. | Disposición `RESTOCK` o `DISCARD`; unicidad de renglón por devolución; trigger inmutable. |
| `cash_session` / `cash_movement` | Turnos, fondos iniciales, entradas, retiros, ventas y reembolsos en efectivo. | Un turno abierto por caja; saldo no negativo; libros inmutables. |
| `cash_opening_count_detail` | Cantidades por denominación capturadas al abrir la caja. | Única por denominación/turno; inmutable; confirmada en la misma transacción de apertura. |
| `cash_audit` / `cash_x_report` / `cash_z_report` / `cash_count_detail` | Auditoría, snapshots X/Z y arqueo de cierre. | Asociaciones por turno; eventos/snapshots/conteos inmutables. |

Los DAO consultan y mutan la base mediante `PreparedStatement` cuando hay datos variables. `DatabaseConnection` activa claves foráneas y `busy_timeout`; `DatabaseInitializer` crea tablas, índices/triggers y ejecuta `PRAGMA quick_check`.

### 3.1 Archivos y almacenamiento local

- Base de datos predeterminada: `data/bienestarpos.db`; propiedad `bienestarpos.db.path` permite cambiarla.
- Imágenes administradas por usuario: `data/images/products/`; la ruta de datos se configura con `bienestarpos.data.dir`.
- Seed académico: `data/images/catalog/category-01.png` a `category-20.png`; varias filas de producto comparten la ilustración de su categoría. No se descargan activos externos obligatorios.
- Ticket e informes se exportan/renderizan en el flujo correspondiente; la impresión depende del entorno externo.

## 4. MVC y responsabilidades

| Capa | Paquetes/recursos de ejemplo | Responsabilidad actual |
|---|---|---|
| Model | `model.Product`, `ShoppingCart`, `SaleCommand`, `AnalyticsSnapshot` | Entidades y resultados del dominio. |
| View | `src/main/resources/fxml`, `css`, `images`, `reports` | Estructura visual y recursos. |
| Controller | `controller.PosController`, `ProductCatalogController`, etc. | Eventos, enlace de campos y coordinación de servicios. |
| Service | `service.SaleService`, `InventoryService`, `ReportService`, etc. | Validación y coordinación de reglas/operaciones. |
| DAO | `interfaces.*Dao`, `dao.impl.Sqlite*Dao` | Persistencia JDBC y conversión de registros. |
| Config/Util | `config.DatabaseConnection`, `util.CurrentSession` | Conexión, inicialización y utilidades transversales. |

## 5. Seguridad y privacidad observables

- El alta inicial aplica límites de formato de usuario, nombre visible y longitud de contraseña. No hay contraseña preconfigurada.
- `PasswordHasher` usa PBKDF2-HMAC-SHA256 con salt aleatorio, 210 000 iteraciones y derivación de 256 bits según la implementación revisada. Las contraseñas se manejan como `char[]` en las rutas de autenticación.
- La capa DAO usa sentencias parametrizadas y mapeo de ordenamiento limitado en el catálogo.
- Los controles de base de datos y pruebas protegen historial de inventario/venta/devoluciones y la atomicidad de checkout/devolución.
- SQLite es local; no se implementa cifrado de archivo, administración completa de roles/permisos, bloqueo progresivo, recuperación de cuenta ni plan de respaldo/restauración verificado. El rol persistido no basta para afirmar autorización efectiva por rol.
- El análisis inteligente es local y no requiere una API externa. No se ha verificado una política de privacidad del comercio ni un plazo de conservación acordado.

## 6. Referencia de requisitos y trazabilidad

Los identificadores RF/RNF están en [01. Contexto y requisitos](01_contexto_y_requisitos.md). La matriz relaciona cada comportamiento con una condición de aceptación; la cobertura automatizada y sus límites se detallan en [04. Validación y pruebas](04_validacion_pruebas_limitaciones.md). Las rutas de código indicadas en este documento son referencias de inspección, no sustituyen diagramas UML de la etapa 9E.
