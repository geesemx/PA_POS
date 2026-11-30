# Manual de usuario — BienestarPOS

## 1. Alcance y estado

Este manual describe las pantallas y operaciones presentes en el código de BienestarPOS. La navegación incluye algunos módulos que se muestran como pendientes; se identifican expresamente para evitar confundirlos con funciones disponibles. El Dashboard está implementado como interfaz, pero actualmente presenta estados vacíos/no disponibles y no debe interpretarse como un resumen con métricas reales.

La aplicación es de escritorio para una tienda de abarrotes. Trabaja con una base SQLite local. No implementa cálculo o desglose de impuestos: el precio de venta del catálogo es el importe comercial que se cobra, conforme a la configuración actual `tax_mode=NONE`; esto no determina obligaciones fiscales.

## 2. Instalación y requisitos

Se requiere JDK 21 o superior, Maven 3.9 o superior y un entorno gráfico capaz de abrir JavaFX. No hay instalador nativo: se ejecuta desde el checkout del proyecto.

1. Instala un JDK y comprueba `java -version` y `mvn -version`.
2. Abre una terminal en la raíz del repositorio.
3. Descarga/resuelve dependencias y compila con `mvn clean package`.
4. Para verificar las pruebas automatizadas ejecuta `mvn test`.

## 3. Configuración y ejecución

La primera ejecución crea `data/bienestarpos.db` y el esquema SQLite necesario. También aplica el catálogo inicial idempotente de 20 categorías, al menos 40 subcategorías y 400 productos con precios de referencia en MXN. Las existencias del catálogo son datos iniciales de muestra, no inventario levantado de una tienda real. Las imágenes genéricas son locales y compartidas por categoría.

```bash
mvn javafx:run
```

Para elegir otra base, pasa la propiedad JVM:

```bash
mvn javafx:run -Dbienestarpos.db.path=/ruta/a/bienestarpos.db
```

La raíz para archivos de datos e imágenes se puede cambiar mediante `-Dbienestarpos.data.dir=/ruta/a/data`. Conserva respaldos antes de mover o reemplazar archivos SQLite. El proyecto no ofrece actualmente un asistente de backup/restore.

## 4. Inicio de sesión

En una instalación sin usuarios, completa primero el formulario de creación del administrador inicial que presenta la aplicación. No existe usuario ni contraseña predeterminados. Guarda las credenciales en un lugar seguro. Después, en **Iniciar sesión**, escribe el usuario y contraseña y selecciona **Iniciar sesión**; Enter desde los campos también envía el formulario. Un error de credenciales se muestra en la pantalla. Al cerrar sesión, se regresa al login.

La interfaz muestra nombre y rol de la sesión. Los roles y permisos, así como la administración de cuentas, se describen en [Administración de usuarios](usuarios.md).

## 5. Dashboard y navegación

El sidebar permite cambiar entre Dashboard, Punto de venta, Productos, Categorías, Inventario, Ventas, Devoluciones, Reportes, Análisis inteligente, Usuarios y Configuración. El elemento seleccionado resalta la sección. Dashboard consulta SQLite: muestra ventas y conteo del día, productos activos, bajo stock, agotados, top cinco vendidos, ventas recientes y alertas. El gráfico refleja ventas por hora del día; sin ventas, los importes reportan cero y las listas/gráfico muestran su estado vacío.

Categorías tiene una pantalla propia para administrar registros activos e inactivos, buscar y gestionar subcategorías. **Usuarios** permite al administrador crear cuentas, asignar los roles disponibles, editar, desactivar/reactivar, restablecer contraseñas y revisar auditoría. **Configuración** abre sus pestañas para preferencias del negocio, ventas, tickets, inventario, seguridad y sistema/respaldo.

## 6. Productos, categorías y subcategorías

1. Abre **Productos**. La tabla presenta el catálogo activo; usa el campo de búsqueda para localizar por nombre, código interno o código de barras y el selector/filtros disponibles para acotar y ordenar la lista.
2. Selecciona **Nuevo producto** para abrir el formulario. Captura código interno, nombre, clasificación, precios, unidad, existencias iniciales y stock mínimo; el código de barras, descripción e imagen se completan cuando corresponda.
3. Selecciona categoría y después una subcategoría compatible. Los precios deben ser válidos y el nombre y código interno son obligatorios; los códigos únicos se validan al guardar.
4. Para asignar imagen, selecciona **Seleccionar imagen**. El sistema copia la imagen elegida al almacenamiento local controlado. Si falta una imagen o no es válida, la vista utiliza una imagen local de respaldo. El catálogo semilla comparte ilustraciones por categoría; no son fotografías únicas de los productos.
5. Usa las acciones de edición o detalles sobre el producto seleccionado. La baja es lógica; el producto no se borra físicamente.
6. Para clasificaciones, abre **Categorías** desde el sidebar. Busca por nombre; selecciona una categoría para consultar sus subcategorías. Usa **Nueva categoría**, **Editar** y **Dar de baja/Activar** según el estado. Las bajas de categoría también desactivan subcategorías y productos relacionados; la reactivación de categoría no reactiva automáticamente esos registros, para evitar restaurarlos sin decisión explícita. Las subcategorías se pueden activar individualmente.

Las existencias posteriores se cambian en **Inventario**, no editando el producto. La cantidad inicial se captura al crear producto y las variaciones operativas deben registrarse como movimientos.

## 7. Inventario, entradas y ajustes

Abre **Inventario**. La vista **Existencias** muestra productos, cantidad, mínimo y estado; la búsqueda/filtros y las métricas permiten identificar disponibles, bajo stock y agotados. **Actualizar** vuelve a consultar los datos.

- **Entrada:** selecciona **Entrada**, el producto, cantidad positiva y motivo; referencia si aplica. Confirma para sumar stock.
- **Salida:** selecciona **Salida** y captura la cantidad/motivo. No se admite que el saldo resultante sea negativo.
- **Ajuste positivo / negativo:** registra la diferencia con motivo y, si aplica, referencia. Asegúrate de elegir el signo correcto.
- **Historial de movimientos:** abre la pestaña correspondiente, aplica filtros y selecciona **Ver detalles** para inspeccionar el movimiento.

Cada operación atribuida a una sesión registra tipo, cantidad, saldos anterior/posterior, fecha, usuario, motivo y referencia. Se persiste el cambio de existencia junto con el movimiento en una transacción. Los movimientos históricos no se eliminan.

## 8. Punto de venta

Abre **Punto de venta**. El panel izquierdo contiene el escáner y el carrito; el derecho contiene la búsqueda, el resumen y las acciones.

Al iniciar sesión sin un turno propio, el sistema abre el flujo obligatorio **Apertura de Caja**. Verifica cajero, caja y fecha/hora; captura el fondo o usa un importe rápido ($500, $1,000, $1,500 o $2,000), que solo llena el campo. Si desglosas billetes/monedas, la suma debe coincidir con el fondo y se guarda junto con la apertura. Las observaciones son opcionales. Confirma **Abrir caja e iniciar turno** para comenzar; cancelar cierra la sesión.

### Buscar y agregar

Presiona **F2** o el botón de búsqueda. Escribe nombre, código interno o código de barras y navega resultados con ↑/↓; **Enter** agrega el seleccionado y **Esc** cierra. Los agotados aparecen deshabilitados. Un lector USB que emule teclado puede usarse en el campo **Escáner**: lee el código de barras o SKU y termina con Enter. Si ya existe una línea para el mismo artículo, otro escaneo incrementa su cantidad en esa línea.

### Carrito y total

Selecciona una línea y usa **Cantidad** para modificarla, **Descuento** para aplicar el descuento permitido o **Quitar** para retirarla. Revisa precio unitario, cantidad, descuento, subtotal y total antes de cobrar. Los importes se calculan con precisión decimal; no se agregan impuestos en la política actual.

Atajos: **F2** abre la búsqueda de productos, **F12** abre/confirma el cobro, **F6** registra una entrada de efectivo, **F7** solicita autorización para retiro, **F8** genera corte X y **F9** inicia corte Z. **Delete/Supr** solicita autorización para quitar la línea seleccionada y **Escape** cancela la operación con confirmación según contexto.

### Cobro

Selecciona **Cobrar** o presiona F12. Elige efectivo, tarjeta o pago mixto. Para efectivo, captura el importe recibido y revisa el cambio. Para tarjeta, captura el importe y, si se proporciona, su referencia. En mixto, captura el efectivo recibido y la parte de tarjeta; ambos deben cubrir exactamente el total después de calcular el cambio en efectivo. La tarjeta no incrementa el efectivo esperado de caja. La venta, asignaciones, actualización del inventario y efectivo neto se guardan en una sola operación; si ocurre un error, se revierte. Evita repetir la confirmación mientras se procesa.

Al completarse, revisa la vista previa del ticket. Puedes usar la impresión disponible si hay impresora configurada, o exportar HTML e imprimirlo desde un navegador. El ticket incluye folio, fecha, cajero, líneas, importes, total, efectivo y cambio.

## 9. Historial de ventas y tickets

Abre **Ventas** y usa filtros por folio, periodo/fecha, cajero y forma de pago según los campos de la pantalla. Actualiza la consulta y selecciona una venta para ver detalles, artículos, total, pago y ticket. Desde el detalle puedes imprimir con el servicio de impresión del escritorio o exportar el ticket HTML para conservar/imprimir una copia. La disponibilidad de impresión física depende del sistema operativo y de una impresora configurada.

## 10. Devoluciones

Abre **Devoluciones**, busca por folio/cajero y fecha, y selecciona la venta original. La tabla inferior muestra el historial de devoluciones asociadas; usa **Ver productos vendidos** o **Ver devolución** para consultar detalles. Para registrar una, pulsa **Registrar devolución**. Añade uno o más artículos vendidos, indica cantidad pendiente de devolución, motivo y disposición por artículo:

- **RESTOCK / reincorporar:** el stock aumenta y se guarda un movimiento de devolución.
- **DISCARD / descartar:** se registra la devolución, pero el stock no aumenta.

No se puede devolver más de la cantidad vendida que siga pendiente. Confirma una sola vez y conserva el folio/comprobante asociado a la venta original. La operación es transaccional. Exporta el comprobante HTML desde la confirmación. La venta original permanece intacta.

## 11. Reportes

Abre **Reportes**, selecciona uno de los diseños disponibles y completa los filtros aplicables (fechas/periodo, categoría, subcategoría, usuario o límite). Pulsa **Generar** y espera el resultado; la vista previa aparece dentro de la aplicación. Usa **Exportar PDF** para guardar el archivo.

Hay 13 diseños para inventario, ventas, devoluciones y resumen ejecutivo. Si un filtro no coincide con datos persistidos, el resultado puede estar vacío. Los reportes por clasificación de ventas usan la clasificación actual del producto, porque las líneas de venta no conservan una copia histórica de categoría/subcategoría.

## 12. Análisis inteligente

Abre **Análisis inteligente**, elige fechas de inicio y fin y pulsa **Analizar**. **Últimos 30 días** carga un intervalo rápido. El panel consulta ventas, devoluciones, existencias y mínimos guardados. Muestra tendencias, productos con movimiento, baja rotación, bajo stock/agotados y sugerencias.

La recomendación local es una estimación determinista, no una predicción segura. Un historial corto o ausente se identifica como limitado; la cobertura y sugerencia dependen del periodo y del mínimo configurado. No se requiere API externa y la versión actual no envía datos a terceros.

## 13. Usuarios y configuración

Para administrar cuentas inicia sesión como **ADMIN** y abre **Usuarios**. Allí puedes filtrar, registrar, editar, activar o desactivar cuentas, restablecer contraseña y revisar la actividad administrativa. Solo existen los roles **ADMIN** y **CAJERO**; el segundo puede usar el POS, consultar el catálogo y revisar únicamente sus ventas. Consulta [la guía de roles y restricciones](usuarios.md) antes de cambiar la última cuenta administradora.

**Configuración** permite editar identidad/datos de contacto, logotipo local, confirmaciones del POS, presentación del ticket y alertas del Dashboard. También informa estado/ruta/tamaño/versiones de SQLite y crea respaldos. Consulta [la guía de Configuración](configuracion.md). La ruta activa de base de datos no puede cambiarse desde la interfaz.

## 14. Solución de problemas

| Síntoma | Qué revisar |
|---|---|
| `mvn` o Java no se reconoce | Instala JDK 21+ y Maven 3.9+; revisa `PATH`, `JAVA_HOME`, `java -version` y `mvn -version`. |
| Maven no inicia JavaFX | Ejecuta desde la raíz con display gráfico accesible; revisa la salida completa de Maven. La carga headless no equivale a abrir la ventana. |
| La base no puede abrirse | Comprueba que la ruta configurada sea escribible, que no esté bloqueada y que el archivo no esté dañado. Conserva copia antes de intervenir. |
| No aparece el alta inicial | La base seleccionada ya contiene un usuario. Confirma `bienestarpos.db.path` y no borres la base para recuperar acceso sin respaldo. |
| Credenciales rechazadas | Verifica usuario/teclado y base activa. No existe contraseña predeterminada; no se puede recuperar desde la pantalla actual. |
| El producto no aparece | Verifica que esté activo, que el término/filtros coincidan y pulsa actualizar. |
| No permite salida o cobro | Comprueba cantidad disponible y que el resultado no sea negativo; valida que haya una sesión autenticada. |
| Imagen no visible | El respaldo local debe mantener la vista utilizable; verifica permisos en la carpeta de datos. No requiere acceso a internet para las imágenes del seed. |
| Reporte vacío o no exporta | Comprueba periodo/filtros, existencia de datos y permisos de escritura en el destino del PDF. |
| No imprime el ticket | Selecciona una impresora disponible en el sistema, o exporta HTML e imprime desde el navegador. |
| Menú dice “Módulo pendiente” | Revisa si estás abriendo una sección que sigue pendiente. Configuración ya está disponible para ADMIN; sus preferencias se explican en la guía enlazada arriba. |

Para obtener detalles técnicos, conserva la consola de Maven y el registro de errores que muestra BienestarPOS. No compartas contraseñas ni la base de datos que contiene credenciales.

## 15. Referencias del proyecto

- [README y comandos de ejecución](../README.md)
- [Especificación académica](documentacion_academica/README.md)
- [Diagramas UML](uml/README.md)
