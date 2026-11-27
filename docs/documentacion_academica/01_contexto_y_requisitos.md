# 01. Contexto y especificación de requisitos

## 1. Introducción

### 1.1 Propósito

Describir requisitos y límites verificables de BienestarPOS para facilitar revisión académica, aceptación incremental y mantenimiento. Los requisitos se derivan de los módulos, servicios, DAO, esquema, recursos y pruebas que existen en el checkout; no expresan automáticamente una necesidad confirmada por un comercio real.

### 1.2 Antecedentes

El proyecto se desarrolla por etapas como una aplicación local de punto de venta para una tienda de abarrotes mexicana. El historial del repositorio registra infraestructura JavaFX/SQLite, catálogo, inventario, cobro en efectivo, historial/devoluciones, reportes JasperReports, análisis local, seed de catálogo e imágenes compartidas por categoría. No se cuenta aquí con una investigación documentada de una tienda específica.

### 1.3 Problemática

La necesidad académica planteada es integrar en una sola aplicación de escritorio operaciones de catálogo, existencias, ventas, devoluciones e informes. La problemática del negocio real —frecuencia de errores, pérdidas, tiempos de cobro u otros indicadores— no ha sido levantada y debe comprobarse con las plantillas de este paquete. No se atribuyen al negocio problemas observados que no estén documentados.

### 1.4 Justificación

El sistema implementa una base local relacional y operaciones con validación e integridad transaccional para evitar registros parciales de venta, inventario o devolución. La documentación organiza requisitos que pueden comprobarse mediante pruebas automatizadas y hace visibles las capacidades que todavía dependen de validación con usuarios o de trabajo posterior.

### 1.5 Objetivos

**Objetivo general:** mantener un POS de escritorio que gestione catálogo, existencias, ventas en efectivo, devoluciones, reportes y análisis mediante una arquitectura JavaFX/MVC y persistencia SQLite.

**Objetivos específicos actuales:** autenticar usuarios; administrar productos/categorías/subcategorías; registrar movimientos auditables; completar ventas con cálculo monetario y cambio; consultar historial y procesar devoluciones; generar reportes con datos reales; calcular indicadores locales; y validar estas funciones con pruebas JUnit.

### 1.6 Alcance

El alcance implementado incluye inicio de sesión y alta del primer administrador, navegación, catálogo, inventario, venta en efectivo, ticket HTML, historial, devoluciones, 16 definiciones JasperReports con exportación PDF/CSV, análisis local y seed de 20 categorías/40 subcategorías/400 productos. El seed crea 20 ilustraciones locales compartidas por categoría, no imágenes individuales por artículo.

El Dashboard conserva estado vacío/indicadores no disponibles; no se deben presentar como métricas operativas completas. La administración general de usuarios, permisos por rol, configuración avanzada, POS con tarjeta/transferencia e integración de impresora/proveedor no están terminados o no están implementados según `docs/PROGRESS.md`. La validación gráfica de JavaFX permanece pendiente.

### 1.7 Definiciones y acrónimos

| Término | Definición en este documento |
|---|---|
| POS | Punto de venta de escritorio. |
| RF / RNF | Requisito funcional / requisito no funcional. |
| DAO | Objeto de acceso a datos; usa JDBC para persistencia. |
| JDBC | API Java de conectividad con bases de datos. |
| FXML | Formato declarativo de las vistas JavaFX. |
| Baja lógica | Desactivar un registro sin borrarlo físicamente. |
| Integración | Prueba de componentes conectados a SQLite temporal u otra dependencia real controlada. |
| Datos limitados | Resultado analítico que no dispone de un periodo completo o suficiente historial para inferir demanda. |

## 2. Negocio y procesos

### 2.1 Descripción del negocio seleccionado

El único dato suministrado como contexto es el tipo de establecimiento objetivo: una tienda de abarrotes mexicana. No se ha identificado nombre, domicilio, tamaño, propietario, horarios, proveedores, volumen, procesos vigentes ni participantes. Completar esos datos requiere levantamiento real.

### 2.2 Análisis de procesos

**Proceso actualmente observado en un negocio:** pendiente. No se recibieron entrevistas, observaciones ni registros de operación.

**Flujos soportados por el software (descripción del comportamiento del código, no afirmación del proceso real del comercio):**

1. Se inicia sesión; si la base no tiene usuarios, el primer arranque permite crear al administrador inicial.
2. En catálogo, el usuario registra/edita artículos y sus clasificaciones. Las existencias se modifican en Inventario.
3. Inventario registra entrada, salida o ajuste con cantidad, motivo, usuario y saldo anterior/posterior.
4. En POS, el cajero busca o escanea productos, ajusta cantidades/descuentos, cobra en efectivo y recibe folio, cambio y ticket.
5. Historial consulta ventas. Devoluciones se asocian con renglones vendidos; cada renglón se reintegra o se marca como descarte.
6. Reportes y Análisis consultan datos guardados. El análisis comunica las limitaciones del periodo disponible.

### 2.3 Entrevista, observación y oportunidades

No se realizó ni se reporta entrevista u observación. El formato de [levantamiento](05_plantilla_levantamiento_negocio.md) debe completarse y aprobarse por el equipo con información real antes de convertir hipótesis en requisitos de negocio. Las oportunidades de mejora quedan como preguntas de investigación: medir tiempo de cobro, errores de captura, discrepancias de stock, manejo de devoluciones y utilidad de los reportes.

## 3. Especificación de requisitos

### 3.1 Convenciones

Las prioridades significan **Alta** (necesaria para el alcance funcional principal), **Media** (apoya operación/consulta) y **Baja** (conveniencia o capacidad no esencial). Estado **Implementado y probado** significa que hay código y evidencia automatizada; **Implementado, validación visual pendiente** significa que la lógica/código existe, pero la interfaz no se validó en una sesión gráfica; **Parcial** indica una capacidad acotada; **Pendiente** indica que no existe en el código revisado. Los criterios siguientes son verificaciones propuestas y no resultados de aceptación de usuarios.

### 3.2 Requisitos funcionales

| ID | Descripción | Prioridad | Criterios de aceptación verificables | Estado |
|---|---|---|---|---|
| RF-001 | El sistema permitirá configurar el primer administrador en una base sin usuarios y autenticará contra credenciales persistidas. | Alta | El alta inicial valida usuario/nombre/longitud de contraseña; un alta posterior como primer administrador se rechaza; autenticación correcta devuelve usuario activo y una incorrecta no crea sesión. | Implementado y probado en integración. |
| RF-002 | El sistema permitirá registrar, editar, buscar, ordenar, filtrar, consultar y dar de baja lógicamente productos. | Alta | DAO SQLite persiste el producto; búsqueda por nombre/código/barcode lo recupera; baja lógica lo excluye de consultas activas y mantiene el registro. | Implementado y probado; QA visual pendiente. |
| RF-003 | El sistema permitirá administrar categorías y subcategorías y asociar subcategorías a su categoría. | Alta | Rechaza nombres requeridos vacíos y duplicados; una subcategoría de otra categoría no puede asignarse al producto; bajas lógicas preservan relaciones históricas. | Implementado en catálogo y probado; el destino Sidebar Categorías muestra estado pendiente. |
| RF-004 | El sistema validará los campos requeridos y límites numéricos de productos. | Alta | Rechaza código/nombre/unidad vacíos, precios inválidos, stock mínimo negativo, stock inicial directo y relación categoría/subcategoría incompatible. | Implementado y probado. |
| RF-005 | El catálogo asociará imágenes locales a productos y mostrará respaldo cuando la ruta no sea utilizable. | Media | Una ruta persistida es relativa; la imagen reside en almacenamiento local; ante archivo ausente o ruta inválida el formulario/detalle no debe impedir otras operaciones. | Implementado para catálogo seed y selector local; imágenes de seed son compartidas por categoría; QA visual pendiente. |
| RF-006 | El sistema consultará existencias y alertará sobre bajo stock o agotados según el mínimo del producto. | Alta | La consulta refleja el saldo persistido y clasifica disponibilidad, bajo stock y agotado usando el mínimo registrado. | Implementado; pruebas de integración disponibles. |
| RF-007 | El sistema registrará entradas, salidas y ajustes positivos/negativos como movimientos con usuario, motivo y saldos. | Alta | Una operación válida actualiza producto y agrega movimiento con saldo anterior/posterior; una salida que produciría saldo negativo no modifica ninguno. | Implementado y probado con SQLite. |
| RF-008 | El sistema registrará el historial de inventario sin permitir modificarlo o eliminarlo por las rutas ordinarias. | Alta | Consultar movimientos por filtro; intentar UPDATE/DELETE en la tabla es bloqueado por triggers. | Implementado y probado. |
| RF-009 | El POS buscará artículos por nombre, código interno o código de barras y admitirá lector tipo teclado. | Alta | La búsqueda devuelve productos reales; el escaneo repetido conserva una sola línea e incrementa cantidad dentro de existencias. | Implementado; carrito probado; QA de lector/dispositivo pendiente. |
| RF-010 | El carrito calculará subtotal, descuento y total usando aritmética decimal. | Alta | Cantidades/descuentos fuera de rango se rechazan; resultados de descuento y redondeo corresponden a `BigDecimal` con dos decimales en importe monetario. | Implementado y probado unitariamente/integración. |
| RF-011 | El POS finalizará ventas en efectivo, validará pago, calculará cambio y registrará una clave de idempotencia. | Alta | Pago menor se rechaza; pago suficiente genera venta/folio/pago; reintento con la misma clave no crea segundo cobro; stock/movimiento y comprobantes se guardan juntos. | Implementado y probado con persistencia. |
| RF-012 | El POS generará una vista previa y una exportación local imprimible del ticket. | Media | El ticket incluye folio, fecha, cajero, líneas, descuentos, total, efectivo y cambio; la exportación escapa texto y se puede abrir como HTML. | Implementado y probado; impresión física depende del dispositivo/software externo. |
| RF-013 | El historial permitirá consultar ventas por folio, usuario/cajero, fecha y forma de pago, y ver detalle/ticket. | Media | Filtros devuelven operaciones persistidas y el detalle corresponde a la venta consultada. | Implementado y probado. |
| RF-014 | El sistema procesará devoluciones parciales o totales ligadas a renglones originales. | Alta | Rechaza venta inexistente, motivo vacío, cantidad mayor a saldo pendiente y duplicado no permitido; conserva venta original. | Implementado y probado. |
| RF-015 | El sistema manejará disposición `RESTOCK` o `DISCARD` por renglón devuelto. | Alta | `RESTOCK` incrementa existencias y registra movimiento `RETURN`; `DISCARD` no aumenta stock; fallo transaccional revierte cabecera, detalle, stock y movimiento. | Implementado y probado. |
| RF-016 | El sistema generará los 13 informes definidos con datos reales, filtros y exportación PDF. | Media | Cada diseño se compila/llena desde SQLite; filtros afectan resultados; sin datos muestra estado vacío; el PDF generado tiene cabecera `%PDF`. | Implementado y probado con JasperReports; validación visual JavaFX pendiente. |
| RF-017 | El módulo de análisis calculará indicadores de ventas/inventario y sugerencias locales con datos limitados claramente señalados. | Media | Los totales, devoluciones, tendencias, stock y sugerencias corresponden a datos persistidos; intervalo incompleto no se presenta como predicción fiable. | Implementado y probado; QA visual pendiente. |
| RF-018 | La instalación inicial incluirá 20 categorías, al menos 40 subcategorías y 400 productos reproducibles. | Media | Ejecutar el seed dos veces en la misma DB conserva 20/40/400 sin duplicar códigos y mantiene relaciones válidas. | Implementado y probado en DB temporal. |
| RF-019 | El Dashboard mostrará métricas y resúmenes reales o un estado vacío/no disponible. | Media | Si la fuente no entrega datos, la interfaz no presenta conteos ficticios. | Parcial: shell y estado vacío implementados; conjunto de indicadores no conectado a métricas reales completas. |
| RF-020 | El sistema administrará usuarios y aplicará permisos diferenciados según rol. | Alta | Un administrador podrá administrar cuentas y el usuario cajero no podrá ejecutar acciones reservadas, con pruebas negativas de autorización. | Pendiente; se guardan roles de usuario, pero no existe módulo completo ni matriz de permisos verificada. |

### 3.3 Requisitos no funcionales

| ID | Descripción | Prioridad | Criterios de aceptación verificables | Estado |
|---|---|---|---|---|
| RNF-001 | La solución se construirá como aplicación Java modular con Maven, JavaFX, FXML y CSS centralizado. | Alta | `mvn clean package` compila bajo el release configurado y los recursos de vistas/estilos se encuentran en classpath. | Implementado y compilado; ventana real pendiente de QA. |
| RNF-002 | La persistencia será relacional, local y accesible por JDBC/SQLite en la integración actual. | Alta | La inicialización crea/verifica esquema y las pruebas de integración usan archivo SQLite temporal real. | Implementado y probado. |
| RNF-003 | Las operaciones monetarias utilizarán decimal exacto y redondeo definido. | Alta | Cálculos usan `BigDecimal`, validan efectivo y comprueban importes/cambio en pruebas unitarias. | Implementado y probado; política tributaria no configurada más allá de `tax_mode=NONE`. |
| RNF-004 | Las operaciones críticas conservarán atomicidad y recuperación mediante rollback ante fallo. | Alta | Pruebas inducen errores de escritura de venta/devolución y verifican que no queden filas ni saldos parciales. | Implementado y probado. |
| RNF-005 | La contraseña no se almacenará en texto plano. | Alta | Persistencia guarda PBKDF2-HMAC-SHA256 con salt aleatorio; login válido/inválido se verifica con pruebas. | Implementado y probado; la política completa de bloqueo/recuperación de cuenta no está implementada. |
| RNF-006 | El acceso a datos limitará inyección SQL con `PreparedStatement` y ordenamiento permitido. | Alta | Búsquedas con texto de entrada no se interpretan como SQL; filtros se enlazan y columnas de orden salen de lista permitida. | Implementado en DAOs revisados; hay prueba de integración de búsqueda parametrizada. |
| RNF-007 | Ventas, pagos, devoluciones y movimientos conservarán rastro histórico no editable por operación ordinaria. | Alta | Triggers/restricciones rechazan actualización o borrado y las pruebas ejercitan el rechazo. | Implementado y probado. |
| RNF-008 | El código mantendrá separación MVC por capas y permitirá probar reglas sin base de datos cuando corresponda. | Alta | Vistas FXML, controladores, servicios y DAO permanecen separados; los perfiles de pruebas unitarias e integración ejecutan de forma independiente. | Implementado; la revisión arquitectónica y compilación no constituyen auditoría formal. |
| RNF-009 | Los datos e imágenes de la aplicación se podrán mantener localmente sin URL externa obligatoria. | Media | Seed crea imágenes bajo `bienestarpos.data.dir`; BD guarda rutas relativas y existe respaldo local. | Implementado; las ilustraciones seed se comparten por categoría. |
| RNF-010 | Las consultas de informes usarán datos persistidos y no mostrarán filas fabricadas cuando no existan resultados. | Alta | Reporte sin coincidencias produce dataset vacío/documento válido sin filas de negocio inventadas. | Implementado y probado en los 13 diseños. |
| RNF-011 | La interfaz debe ser comprensible, operable por teclado en el flujo POS y mostrar errores/estados. | Media | Atajos F2/F4/Delete/Escape están configurados; tareas observadas con cajeros identifican problemas de interacción antes de aceptación. | Parcial: atajos y feedback en código; pruebas UX y accesibilidad visual están pendientes. |
| RNF-012 | El sistema debe cumplir objetivos de tiempo de respuesta y capacidad acordados para el negocio. | Media | Definir carga y percentiles con usuarios/datos representativos y medir búsqueda, checkout y reporte en equipo objetivo. | Pendiente: no se han acordado umbrales ni ejecutado benchmarks. |
| RNF-013 | La aplicación debe recuperar información después de fallos y permitir respaldo/restauración de base y archivos. | Alta | Documentar y probar copia consistente/restauración de SQLite más imágenes. | Pendiente: no hay mecanismo de backup/restore probado descrito como funcionalidad. |
| RNF-014 | La aplicación debe operar en las plataformas de escritorio acordadas con Java/JDK soportado. | Media | Verificar versión objetivo de OS/JDK, carga completa JavaFX y controladores JDBC/Jasper en cada plataforma soportada. | Parcial: Maven compila con release 21 y JavaFX 21; matriz de sistemas operativos/QA gráfico no está validada. |

### 3.4 Restricciones

- Aplicación de escritorio Java; JavaFX/FXML/CSS, Maven, JDBC y SQLite local en la configuración actual.
- El acceso provisional a SQLite está aislado en `DatabaseConfig`/`DatabaseConnection`; no se encontraron clases JDBC del profesor en el checkout.
- El pago operativo implementado es efectivo. El esquema contempla métodos adicionales, pero no constituye integración de tarjeta/transferencia.
- El precio del catálogo se cobra como importe comercial sin cálculo/desglose fiscal; existe `tax_mode=NONE`. Esto no interpreta obligaciones fiscales.
- No existe gestión completa de usuarios/permisos ni administración avanzada de ajustes.
- El POS no requiere ni presenta imágenes. Las imágenes seed son ilustraciones genéricas por categoría.
- El QA gráfico depende de display compatible y almacenamiento de caché JavaFX.

### 3.5 Supuestos pendientes de validación

- La tienda objetivo utilizará una computadora local con periféricos estándar; hardware, conectividad, volumen y sistema operativo deben confirmarse.
- El catálogo de prueba y los precios de referencia no son cotizaciones ni catálogo aprobado de un negocio.
- El primer administrador se configura localmente; prácticas de alta, respaldo, recuperación y control de cuentas deberán acordarse.
- Impuestos, facturación, privacidad/retención legal, impresión y protocolos de caja no están definidos por el equipo/negocio.
- La priorización aquí es técnica/académica y debe validarse con el equipo y con usuarios reales.
