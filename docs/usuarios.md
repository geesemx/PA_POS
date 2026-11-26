# Administración de usuarios y permisos

## Roles disponibles

El esquema vigente admite dos roles: **ADMIN** y **CAJERO**. No existe el rol SUPERVISOR; agregarlo requiere definir primero sus permisos y una migración explícita. No se crean cuentas o contraseñas predeterminadas.

| Capacidad | Administrador | Cajero |
|---|---:|---:|
| Dashboard | Sí | No |
| Punto de venta | Sí | Sí |
| Consultar productos | Sí | Sí |
| Crear/editar/baja de productos y clasificaciones | Sí | No |
| Consultar inventario | Sí | No |
| Registrar entradas, salidas y ajustes | Sí | No |
| Historial de ventas | Todas | Solo las propias |
| Devoluciones | Sí | No |
| Reportes y análisis | Sí | No |
| Administrar cuentas | Sí | No |
| Configuración | Sección disponible; preferencias del negocio pendientes | No |

Los permisos se aplican en navegación, controladores de vistas restringidas y servicios. Los servicios de escritura validan la sesión actual; no se confía solamente en ocultar botones. `SqliteUserAdministrationDao` vuelve a verificar que el actor siga siendo un administrador activo dentro de cada transacción.

## Crear una cuenta

1. Inicia sesión como administrador.
2. Abre **Usuarios** y selecciona **Registrar usuario**.
3. Captura nombre, apellidos, nombre de usuario y uno de los roles disponibles.
4. Introduce y confirma una contraseña de 10 a 128 caracteres.
5. Guarda. El nombre de usuario debe tener entre 3 y 40 caracteres y solo letras, números, punto, guion o guion bajo; es único sin distinguir mayúsculas.

Una cuenta nueva inicia activa. No hay baja física: desactivar conserva identificadores y referencias de ventas/movimientos. Las cuentas pueden reactivarse.

## Editar y controlar cuentas

Selecciona una cuenta en la tabla para editar su nombre, usuario o rol; cambiar su estado; restablecer su contraseña; o consultar su bitácora. El usuario puede buscar por nombre/usuario y filtrar rol o estado.

No es posible desactivar la cuenta propia desde la sesión actual ni cambiar su propio rol. El sistema impide degradar o desactivar al último administrador activo. Para mantener acceso administrativo, crea y prueba primero otra cuenta ADMIN antes de retirar la cuenta actual.

El restablecimiento exige una contraseña nueva y confirmación. No existe consulta de contraseñas. La aplicación almacena PBKDF2-HMAC-SHA256 con salt aleatorio, siguiendo el hasher existente. Los valores y hashes no se guardan en la auditoría. La interfaz borra los campos de contraseña después de capturar la entrada; la memoria interna de controles JavaFX no constituye una garantía de borrado forense.

## Auditoría e historial

Se registran altas, cambios, cambios de rol, desactivaciones, reactivaciones y restablecimientos, junto con actor, usuario afectado, fecha y detalles no secretos. La base impide actualizar o borrar eventos de auditoría. Las ventas nuevas guardan el nombre y usuario del cajero como snapshot; cambiar el nombre de cuenta no altera la atribución visible de ventas existentes.

## Migración y compatibilidad

Al arrancar, `DatabaseInitializer` añade `first_name` y `last_name` a bases anteriores cuando hacen falta, crea la bitácora y añade snapshots de cajero a ventas. Completa los nombres vacíos desde el `display_name` anterior y conserva IDs, contraseñas, estados, roles, ventas y movimientos. La versión de esquema es 6. La migración es aditiva; se recomienda conservar una copia de la base antes de actualizar.

## Límites actuales

- Solo existen ADMIN y CAJERO. No hay editor configurable de permisos ni rol SUPERVISOR.
- No hay caducidad, recuperación autónoma ni política de intentos/bloqueo de contraseñas.
- La cuenta no se elimina físicamente para preservar trazabilidad.
- La pantalla avanzada de preferencias del negocio sigue pendiente.
- La verificación automatizada confirma persistencia, permisos y FXML estructural; la prueba visual JavaFX requiere un escritorio disponible.

## Verificación automatizada

Las pruebas `UserAdministrationIntegrationTest` usan una base SQLite temporal y verifican alta, filtros, autenticación, desactivación/reactivación, duplicados, confirmación de contraseña, protecciones del administrador, restablecimiento, bitácora e identidad histórica de ventas. `AccessControlServiceTest` comprueba permisos ADMIN/CAJERO y denegación sin sesión. `DatabaseInitializerTest` verifica la migración desde una base legado con trigger de inmutabilidad. `FxmlResourcesTest` comprueba el XML, los campos y handlers asociados y la disponibilidad del recurso.

Ejecuta toda la suite con `mvn clean test`; el resultado registrado para esta implementación es 59 pruebas aprobadas.
