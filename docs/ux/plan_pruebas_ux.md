# Plan de pruebas UX — BienestarPOS

## Estado y objetivo

**Estado:** protocolo preparado; ejecución pendiente. No se han realizado sesiones ni hay resultados que reportar.

Evaluar si una persona puede completar tareas comunes del catálogo, inventario, caja, historial, devoluciones y reportes, reconocer el resultado de cada acción y recuperarse de errores sin ayuda indebida. Identificar problemas de comprensión, navegación, carga cognitiva, accesibilidad y feedback; priorizar mejoras con evidencia observada.

## Metodología

- Prueba moderada, presencial o remota con pantalla compartida, de una persona a la vez.
- Duración prevista: 45–60 minutos por persona, incluida introducción y cierre. El tiempo real se registra, no se presupone.
- Pensamiento en voz alta: pedir que la persona narre qué busca y qué espera, sin sugerir botones ni pasos.
- Protocolo: consentimiento → perfil no identificable → breve familiarización → tareas en orden alternado si el moderador lo considera seguro → pregunta neutral al terminar cada tarea → cierre.
- Registrar pantalla/notas solo con consentimiento. No capturar contraseñas, datos personales reales, pagos reales ni información comercial confidencial.
- Usar entorno de prueba con base temporal/copia controlada y datos de demostración; evitar destruir o contaminar la base operativa. Identificar en notas el estado de datos disponible y la versión revisada.
- El moderador puede detener una acción que amenace datos reales. Si el entorno o un módulo no está disponible, registrar “bloqueada/no evaluable” y motivo; no sustituirlo con una simulación.

## Perfil y muestra

Reclutar **al menos 3 personas** que representen posibles usuarios de la tienda; no se afirma que ya hayan sido reclutadas. Perfil deseado:

1. Persona con experiencia en caja/POS.
2. Persona que realice recepción o control de inventario.
3. Persona propietaria/administradora o con responsabilidad de consultar ventas.

Una persona puede tener más de un perfil; anotar experiencia relevante sin nombre, teléfono, correo ni datos sensibles. Si no se consiguen los tres perfiles, documentar la limitación en lugar de atribuir perfiles no observados.

## Escenarios y tareas

Leer el contexto de tarea sin indicar dónde hacer clic. El moderador no debe inventar datos de negocio; usar valores neutros preparados para la base de prueba y anotarlos en el registro.

| ID | Escenario neutral | Tarea solicitada | Criterio observable de éxito |
|---|---|---|---|
| UX-01 | La tienda incorporará un artículo al catálogo. | Registrar un producto de prueba con código único, nombre, categoría/subcategoría, precios válidos, unidad y mínimo. | El producto se guarda una sola vez y aparece en la consulta con los valores esperados. |
| UX-02 | Se necesita conocer la disponibilidad antes de reponer. | Consultar existencias de un producto e identificar cantidad y estado frente al mínimo. | La persona encuentra el renglón correcto e interpreta cantidad y alerta. |
| UX-03 | Una persona compra artículos y paga en efectivo. | Agregar dos productos, revisar carrito y completar venta con efectivo suficiente. | Se confirma una venta y se reconoce total, efectivo, cambio y ticket; en entorno aislado. |
| UX-04 | Un cliente solicita un artículo por nombre o código. | Encontrar el producto mediante búsqueda; si hay lector de prueba disponible, escanear un barcode. | Se distingue el producto correcto. Registrar por separado si no se dispone de lector. |
| UX-05 | Llegó mercancía a la tienda. | Registrar una entrada de cantidad definida al producto de prueba con motivo. | Existencias aumentan y movimiento asociado queda visible con cantidad/motivo. |
| UX-06 | La persona encargada debe revisar operaciones recientes. | Consultar ventas y abrir el detalle/ticket de una venta de prueba. | La persona localiza la venta y reconoce folio, productos, total y pago. |
| UX-07 | Se devolverá una parte de una compra de prueba. | Abrir la venta, seleccionar producto/cantidad, indicar motivo y elegir reincorporar o descartar. | Se registra devolución válida vinculada a la venta; el usuario explica el efecto de la disposición en stock. |
| UX-08 | Se requiere un resumen para un periodo. | Seleccionar un reporte, aplicar un periodo disponible, generar vista previa y exportar PDF. | Se visualiza el resultado y se guarda PDF en ubicación temporal acordada. |

Si el estado del sistema impide una tarea (por ejemplo, datos insuficientes o controlador/periférico no disponible), no introducir datos falsos para hacerla parecer exitosa: marcar no evaluable, capturar motivo y conservar el hallazgo.

## Criterios y métricas

Para cada tarea, registrar resultado **completada sin ayuda / completada con ayuda / no completada / bloqueada-no evaluable**, tiempo desde lectura hasta resultado, errores observados, solicitudes de ayuda y comentarios. El tiempo se detiene al completar o abandonar. No fijar umbrales de aceptación sin acuerdo con el responsable del negocio; comparar patrones entre tareas y participantes y reportar el número de observaciones junto a cualquier porcentaje.

Observar además: navegación y orientación, comprensión de etiquetas, prevención/recuperación de errores, confirmaciones, visibilidad del estado, consistencia, legibilidad, foco/teclado, contraste y necesidad de aprendizaje. Separar comentario literal de interpretación del evaluador.

## Registro de observaciones y errores

Usa el [formato por sesión](formatos/registro_sesion.md). Por cada incidente anota código, tarea, acción previa, resultado esperado por la persona, resultado observado, severidad acordada, recuperación, cita/comentario si se autorizó y evidencia sin datos personales. Clasificación sugerida: bloqueante (impide continuar), alta (resultado incorrecto o requiere ayuda importante), media (desvío/recuperación difícil), baja (molestia o mejora). La clasificación no sustituye la descripción observable.

## Formato de evaluación y síntesis

Después de cada tarea, preguntar sin inducir: “¿Qué tan fácil o difícil fue?” (escala 1–5, donde 1=muy difícil y 5=muy fácil), “¿Qué esperabas que ocurriera?” y “¿Qué cambiarías?”. Al final, preguntar qué tarea fue más difícil, cuál fue más clara y qué dudas quedaron.

Al sintetizar, informar fechas de sesión, perfil agregado, tareas evaluadas/no evaluables, número de participantes reales, mediana/rango de tiempos cuando haya suficientes registros, errores por patrón y citas anonimizadas autorizadas. Diferenciar hallazgo, interpretación y recomendación; indicar tamaño de muestra y limitaciones. No inferir satisfacción general de tres personas ni presentar una observación como ley universal.

## Recomendaciones para quien modera

- Usar el mismo build, tamaño de ventana y datos de prueba en todas las sesiones; anotar la versión.
- Leer instrucciones neutrales idénticas y evitar enseñar durante la primera ejecución. Si se da ayuda, registrarla.
- No corregir silenciosamente errores ni rellenar campos en nombre de la persona.
- Facilitar teclado/lector solo si forma parte del escenario y el dispositivo está disponible.
- Hacer respaldo/restauración del entorno de prueba entre sesiones para no dejar ventas, devoluciones o movimientos residuales que condicionen la siguiente sesión.
- Revisar hallazgos con el equipo y priorizar por impacto, frecuencia observada y coste de corrección; validar cambios con nuevas sesiones.
