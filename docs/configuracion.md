# Módulo de Configuración

## Acceso y persistencia

El módulo se abre desde el menú lateral **Configuración** y requiere una sesión ADMIN. `SettingsService` comprueba permisos y valida entradas; `SqliteSettingsDao` persiste las preferencias como claves en la tabla `app_setting` existente, mediante `PreparedStatement` y transacción. No se crea una tabla paralela. Los valores se recuperan al reiniciar; si una clave aún no existe, se presenta el valor predeterminado.

## Datos del negocio

Se pueden editar nombre comercial (obligatorio, hasta 100 caracteres), propietario (opcional), dirección, teléfono, correo, RFC y mensaje del ticket. Correo, teléfono y RFC se validan antes de guardar. Estos datos se usan en los tickets nuevos y reimpresos. El logo acepta PNG/JPG hasta 8 MB, se valida por firma y decodificación, se copia a `data/images/business/` y se referencia con ruta relativa. El HTML del ticket lo incrusta localmente como data URI; no depende de un servidor o URL externa.

La pantalla ofrece una vista previa del encabezado y pie, sin inventar una venta ni datos de operación. Al guardar preferencias modificadas se solicita confirmación.

## Operación del POS

- Moneda: **MXN**, fija en esta versión. No hay conversión de divisas.
- “Confirmar antes de registrar venta” activa una confirmación previa al diálogo de cobro.
- “Confirmar antes de cancelar” controla la confirmación de cancelación cuando el carrito tiene artículos.
- No se permite vender con stock insuficiente. La interfaz solo explica esta regla y no ofrece un control para relajarla; `SaleService` mantiene la validación.

## Tickets

Se puede elegir formato HTML de 58 mm, 80 mm o carta y mostrar/ocultar cajero, fecha y hora, folio, detalle de productos y descuentos. Los totales del cobro siempre se conservan. La configuración se aplica a vista previa de POS, detalle/reimpresión de ventas, exportación HTML e impresión desde la vista de texto. Imprimir físicamente depende de los dispositivos y opciones de impresión del sistema; la preferencia de formato define el HTML, no reconfigura el driver de una impresora.

El formato comercial continúa sin desglose de impuestos (`tax_mode=NONE`); Configuración no crea obligaciones ni cálculos fiscales.

## Inventario

La opción de alertas controla la lista de alertas de inventario del Dashboard. Las tarjetas/conteos de stock y las vistas del módulo Inventario siguen disponibles. El nivel bajo continúa determinado por el stock mínimo **individual** guardado en cada producto. No se introduce un umbral global. Los productos agotados no se pueden agregar a una venta.

## Seguridad

La autorización se valida en el servicio y en la vista; no depende de ocultar el botón. La configuración está limitada a ADMIN. El acceso que necesita el ticket del cajero devuelve solo el perfil/presentación de ticket y no le da acceso administrativo a las demás preferencias. Las reglas de roles se gestionan en el módulo Usuarios. No existen aquí controles de sesión, cambio de roles ni desbloqueo de stock.

## Sistema y base SQLite

La pestaña muestra estado de conexión/`quick_check`, ruta de la base activa, tamaño, fecha de modificación, versión del esquema, ruta del directorio de almacenamiento y fecha del último respaldo. La base continúa seleccionándose con `-Dbienestarpos.db.path=...`; el directorio de datos con `-Dbienestarpos.data.dir=...`. La interfaz no cambia rutas ni mueve bases.

### Crear respaldo

1. Abre **Sistema y respaldos**.
2. Selecciona **Crear respaldo SQLite…** y elige destino y nombre de archivo `.db` o `.sqlite`.
3. La aplicación invoca la API `backup` de SQLite sobre una conexión JDBC abierta, escribe primero un archivo temporal junto al destino y ejecuta `PRAGMA quick_check` y una comprobación de esquema.
4. Solo después de validar el temporal lo mueve al destino. El estado muestra el archivo final y registra la hora del respaldo.

El respaldo se puede abrir como una base aparte para inspección. **No hay restauración desde la interfaz**; no se sustituye la base activa y no se ofrece un botón ficticio. Conserva una copia independiente antes de operaciones de mantenimiento.

## Pruebas y límites

`SettingsServiceIntegrationTest` verifica persistencia entre instancias, validación, acceso por rol, exportación de ticket según preferencias, logo local y respaldo SQLite validado/no destructivo. `FxmlResourcesTest` comprueba XML, ids, handlers y recurso CSS. Se ejecuta con `mvn clean test`.

La pantalla se valida estructuralmente, pero no se pudo abrir el toolkit JavaFX en una sesión gráfica en este entorno. No se afirma que la prueba automatizada haya comprobado el diseño visual ni que se hayan probado impresoras físicas. Los datos de negocio son locales; el email, propietario y RFC no se transmiten a terceros.
