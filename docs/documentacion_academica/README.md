# Documentación académica de BienestarPOS

Esta carpeta describe el sistema implementado en el repositorio y distingue los requisitos implementados, los parcialmente implementados y los pendientes. La organización toma como guía la ingeniería de requisitos de [ISO/IEC/IEEE 29148:2018](https://www.iso.org/standard/72089.html) y el modelo de calidad de producto de [ISO/IEC 25010:2023](https://www.iso.org/standard/78176.html). Estas referencias orientan la estructura; BienestarPOS no está certificado ni se afirma conformidad formal con ellas.

## Documentos

- [01. Contexto y especificación de requisitos](01_contexto_y_requisitos.md): propósito, antecedentes, problemática, alcance, negocio, procesos y catálogos RF/RNF con prioridad, criterios de aceptación y estado.
- [02. Arquitectura, tecnologías, datos y seguridad](02_arquitectura_datos_seguridad.md): diseño MVC por capas, tecnología y esquema SQLite realmente presente.
- [03. Interfaces y calidad del producto](03_interfaces_y_calidad.md): vistas existentes, evaluación explicativa basada en ISO/IEC 25010 y límites de la evaluación.
- [04. Validación, pruebas y limitaciones](04_validacion_pruebas_limitaciones.md): evidencia automatizada disponible, cómo reproducirla, cobertura y verificaciones pendientes.
- [05. Plantilla de levantamiento del negocio](05_plantilla_levantamiento_negocio.md): formato para entrevistas y observación; todavía no contiene datos de participantes ni resultados.
- Diagramas UML Mermaid (etapa 9E): [índice y visualización](../uml/README.md).

## Control de versión y alcance

- **Sistema documentado:** checkout de BienestarPOS disponible en este repositorio.
- **Fecha de elaboración:** 2026-11-26.
- **Responsable/equipo:** pendiente de completar por el equipo.
- **Fuentes primarias:** código bajo `src/main`, vistas bajo `src/main/resources`, pruebas bajo `src/test`, `README.md` y `docs/PROGRESS.md`.
- **Límite:** esta especificación refleja el estado actual del código. No sustituye entrevistas, validación con usuarios, mediciones de rendimiento, auditoría de seguridad ni evaluación formal de conformidad.
