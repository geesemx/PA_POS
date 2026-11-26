# 03. Diseño de interfaces y calidad del producto

## 1. Diseño de interfaces

La implementación usa JavaFX, FXML y una hoja CSS centralizada. Las vistas declarativas enlazan controladores; no se presenta esta revisión documental como una prueba de usabilidad con usuarios.

| Pantalla/flujo | Objetivo y usuario previsto | Distribución/flujo verificado en código | Retroalimentación / accesibilidad conocida |
|---|---|---|---|
| Inicio de sesión | Permitir acceso a personal registrado. | Formulario de credenciales; si la base no tiene usuarios se ofrece primero el alta de administrador. | Rechazo de credenciales, flujo de alta y errores visibles. Contraste/lector de pantalla no evaluados formalmente. |
| Layout principal | Cambiar entre módulos. | Sidebar, encabezado y área de contenido; la selección navega a FXML o muestra estado pendiente. | Módulo seleccionado y textos contextuales; QA visual pendiente. |
| Dashboard | Consultar resumen operativo. | Tarjetas, gráfica y tablas/alertas contempladas; el servicio puede entregar valores vacíos/no disponibles. | No debe fabricarse información. La fuente de métricas no se ha validado con datos de una tienda real. |
| Productos | Consultar y administrar catálogo/clasificaciones. | Búsqueda, filtro, ordenamiento, tabla, alta/edición, detalle y gestión de categorías/subcategorías; selector/preview de imagen. | Validaciones y alertas; placeholder ante ruta no disponible. Visual JavaFX pendiente. |
| Inventario | Revisar stock y capturar movimientos. | Indicadores, tabla de existencias, búsqueda/filtros, alta de entrada/salida/ajuste e historial. | Errores de validación, confirmaciones y saldo anterior/posterior. QA visual pendiente. |
| Punto de venta | Registrar una venta rápidamente. | Búsqueda/código de barras, lista, carrito, descuentos, total, efectivo/cambio y finalización. | Atajos F2, F4, Escape y Delete; la captura con lector físico no fue probada aquí. |
| Ventas/devoluciones | Consultar venta y registrar devolución. | Filtros, detalle/ticket, selección de renglones/cantidad/motivo/disposición y comprobante. | Validaciones y confirmación transaccional. Impresión física depende del equipo. |
| Reportes | Generar consulta documentada. | Selector/filtros, generación, preview de páginas e importación/exportación PDF. | Estado sin datos, progreso/errores. Rendering PDF/PNG probado, diálogo gráfico no visualmente probado. |
| Análisis inteligente | Interpretar historial persistido y stock. | Filtros temporales, indicadores, tendencia, resumen y tabla de recomendaciones. | Explica base limitada/algoritmo; el usuario real no evaluó la comprensión del texto. |
| Usuarios/configuración | Administrar administración general. | Sidebar muestra estado de módulo pendiente, salvo flujo de primer administrador. | No presentar como implementada una administración completa. |

### 1.1 Colores y retroalimentación

El CSS común sigue el lenguaje visual de escritorio azul/gris y sidebar oscuro definido en `src/main/resources/css/app.css`; los colores y tokens deben verificarse visualmente en pantalla calibrada. El proyecto incluye estados vacíos, errores, confirmaciones y ayudas en los flujos desarrollados. No se declara cumplimiento WCAG ni una evaluación formal de accesibilidad; faltan pruebas de contraste, navegación con lector de pantalla, escalado y tamaños de texto.

### 1.2 UX no evaluada

Los usuarios previstos son cajeros y personal responsable de catálogo/inventario, todavía por confirmar con el negocio. Las tareas, escenarios, consentimiento y hoja de observación se prepararán en la subetapa 9F; en esta etapa no se simulan participantes ni resultados.

## 2. Calidad del software como modelo de análisis

ISO/IEC 25010:2023 define un modelo de calidad de producto con nueve características. Este documento lo usa como vocabulario explicativo para mapear evidencia y brechas, no como auditoría, evaluación certificada ni declaración de conformidad. La edición 2023 denomina **interaction capability** a la característica que comprende las capacidades de interacción del usuario; aquí se incluye bajo “usabilidad/interacción” para atender el vocabulario académico solicitado. Referencia: [ficha oficial ISO/IEC 25010:2023](https://www.iso.org/standard/78176.html).

| Característica solicitada / característica de modelo | Aplicación a BienestarPOS | Evidencia y estado | Pendiente / criterio propuesto |
|---|---|---|---|
| Funcionalidad / adecuación funcional | Capacidad, corrección y pertinencia de catálogo, stock, venta, devolución, informes y análisis. | Pruebas unitarias e integración validan flujos y resultados persistidos; algunos destinos (usuarios, ajustes) siguen pendientes. | Trazar cada RF a caso de aceptación y validar con el negocio antes de declarar cobertura total. |
| Usabilidad / interaction capability | Interacción del cajero, navegación, aprendizaje, operabilidad, protección contra error y accesibilidad. | Estructura de pantallas, validaciones y atajos definidos; no hay sesión UX ni carga visual real de JavaFX registrada. | Completar tareas observadas con usuarios, errores, tiempos y accesibilidad en etapa posterior. |
| Rendimiento / performance efficiency | Tiempo de respuesta, capacidad y consumo de recursos para búsquedas/checkout/reportes. | Hay búsqueda con debounce y DAOs indexados; no se ejecutaron benchmarks ni existe SLO numérico aprobado. | Acordar dataset/equipo/carga objetivo, medir percentiles y fijar límites de aceptación; no afirmar rapidez sin medición. |
| Seguridad | Confidencialidad, integridad, autenticidad y responsabilidad. | Hash PBKDF2 con salt; SQL parametrizado; triggers de inmutabilidad; sesión de usuario y rollback probados. | Falta verificar permisos de rol completos, protección local del archivo SQLite, bloqueo de cuenta, recuperación, copias y análisis de amenazas. |
| Mantenibilidad | Modularidad, analizabilidad, modificabilidad, reusabilidad y testabilidad. | Separación Model/View/Controller/Service/DAO, recursos externos y perfiles de pruebas; compilation/test reproducibles. | Revisión estática, convenciones, cobertura cuantitativa y pruebas de migraciones aún no son parte de esta evaluación. |
| Fiabilidad | Madurez, disponibilidad, tolerancia a fallos y recuperabilidad. | Pruebas inducen fallos y verifican rollback en venta/devolución; restricciones e idempotencia protegen consistencia. | No se ha probado backup/restore, recuperación ante corrupción, corte de energía ni disponibilidad operacional. |
| Compatibilidad | Coexistencia/interoperabilidad con JDK, JavaFX, SQLite, impresoras y sistemas objetivo. | Dependencias Maven declaradas; build y Jasper pasan en el entorno de desarrollo. | No hay matriz probada de sistemas operativos, drivers, lectores de código o impresoras. JavaFX gráfico sigue pendiente. |
| Flexibilidad (modelo 2023) | Adaptación a configuraciones y cambios de entorno. | Ruta de DB/datos configurable y contrato `PaymentProcessor`; el análisis opera sin IA externa. | Cambios de esquema/migraciones y despliegue entre equipos no tienen estrategia formal. |
| Seguridad funcional / safety (modelo 2023) | Reducción de riesgos derivados de decisiones/acciones del software. | Validaciones de stock, atomicidad y rechazo de pagos insuficientes evitan varias inconsistencias observables. | No se hizo análisis de peligros ni evaluación de seguridad de operación; no se presenta como software safety-critical. |

### 2.1 Interpretación

Las medidas anteriores son un mapa de evidencia y preguntas de aceptación, no calificaciones numéricas. Ninguna propiedad de calidad se presume por utilizar una tecnología o por tener pruebas. En particular, el rendimiento, accesibilidad, compatibilidad multiplataforma y experiencia real del cajero permanecen sin medir.

## 3. Referencia de proceso de requisitos

La especificación RF/RNF utiliza identificadores únicos, prioridades, criterios comprobables y estados que pueden trazarse a recursos, código y pruebas. Esta organización se inspira en ISO/IEC/IEEE 29148:2018, documento de procesos y contenido de información de requisitos. No se declara que el proceso del equipo haya sido auditado ni certificado. Referencia: [ficha oficial ISO/IEC/IEEE 29148:2018](https://www.iso.org/standard/72089.html).
