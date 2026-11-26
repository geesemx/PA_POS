# Diagramas UML de BienestarPOS

Los archivos `.md` contienen diagramas Mermaid, organizados por tipo. Los diagramas describen el checkout inspeccionado; sus notas hacen explícitas las funcionalidades parciales y pendientes. Los nombres de clases/métodos se cotejaron con `src/main/java`; no se dibujan actores externos no presentes en el flujo.

## Índice

- [Casos de uso](casos_de_uso/01_casos_de_uso.md)
- [Modelo de clases](clases/01_modelo_de_clases.md)
- [Arquitectura MVC](arquitectura/01_arquitectura_mvc.md)
- Actividades: [autenticación y producto](actividades/01_autenticacion_producto.md), [inventario](actividades/02_inventario.md), [venta, pago y ticket](actividades/03_venta_pago_ticket.md), [devolución](actividades/04_devolucion.md), [reporte y recomendación](actividades/05_reporte_recomendacion.md)
- Secuencias: [inicio de sesión](secuencia/01_inicio_sesion.md), [registro de producto](secuencia/02_registro_producto.md), [movimiento de inventario](secuencia/03_movimiento_inventario.md), [venta, pago y ticket](secuencia/04_venta_pago_ticket.md), [devolución](secuencia/05_devolucion.md), [reporte y recomendación](secuencia/06_reporte_recomendacion.md)

## Cómo visualizarlos

1. Abre cualquier archivo Markdown en GitHub o en un visor/editor que renderice bloques Mermaid. El bloque fuente está etiquetado con el lenguaje `mermaid`.
2. Para visualizar localmente sin configurar el renderizador del editor, copia solo el contenido Mermaid del bloque y pégalo en [Mermaid Live Editor](https://mermaid.live/). Si se usa ese servicio web, evita pegar datos privados o capturas con información del negocio.
3. Los `.md` y sus bloques fuente son el artefacto editable. No se incluyen imágenes exportadas porque pueden quedar desactualizadas respecto del código.

## Convenciones y límites

- Casos de uso, clases, arquitectura, actividades y secuencias usan sintaxis Mermaid (`flowchart`, `classDiagram` y `sequenceDiagram`). Las actividades se expresan como flujos con nodos de acción y decisión.
- El actor se denomina **Usuario de la aplicación**: el código admite `ADMIN` y `CAJERO`, pero no aplica una matriz de permisos diferenciada. No se presenta la etiqueta de rol como autorización.
- La navegación **Categorías** del sidebar, administración completa de usuarios/permisos, ajustes avanzados, pagos de tarjeta/transferencia, Dashboard con métricas persistidas y respaldo/restauración se señalan como pendientes donde corresponde.
- Los flujos de alta inicial de administrador, venta en efectivo, impresión/exportación HTML de ticket, reintegro/descarte y recomendaciones locales se dibujan solo hasta donde llegan las clases actuales.
- No se afirma conformidad formal o certificación UML. La carga gráfica de JavaFX tampoco se deriva de estos diagramas.
