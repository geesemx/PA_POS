# Instrucciones permanentes del proyecto

## Migración autorizada a Rust

El usuario solicitó reescribir la aplicación de escritorio en Rust sobre la rama `rust`. Esta instrucción reemplaza para la migración las tecnologías Java/JavaFX descritas abajo. Mantén la versión Java hasta validar paridad funcional con Rust; no declares terminada ni retires Java mientras queden capacidades sin portar.

## Contexto

Este repositorio desarrollará un punto de venta de escritorio para una tienda de abarrotes mexicana como proyecto integrador universitario. El sistema debe ser funcional, profesional, estable, mantenible y cumplir los requisitos académicos. Antes de cada etapa, inspecciona el estado actual del repositorio y conserva toda funcionalidad existente.

## Tecnologías y arquitectura obligatorias durante la migración

- Rust estable (edition 2021 o superior), GUI de escritorio nativa con egui/eframe y Cargo.
- SQLite relacional con rusqlite; conserva la base existente y usa transacciones con rollback en operaciones críticas.
- Arquitectura por capas equivalente a MVC: Model, View, Controller, Service, DAO y Util.
- Los controladores coordinan vistas y servicios; no escriben SQL ni concentran reglas de negocio complejas. Las vistas egui presentan estado y eventos; los DAO se limitan a persistencia.
- Conserva formatos de datos e interoperabilidad durante el port. No inventes APIs o clases del profesor.

No uses ORM, frameworks web ni arquitecturas distintas de capas/MVC para el cliente de escritorio Rust.

## Calidad y seguridad

- No sustituir persistencia por datos ficticios ni dejar botones sin acción, métodos vacíos, excepciones ignoradas o errores ocultos.
- Validar entradas, controlar permisos, proteger contraseñas con hash y prevenir SQL injection, ventas duplicadas e inconsistencias.
- Mantener historial de movimientos; no borrar físicamente ventas ni movimientos históricos.
- Evitar cambios ajenos a la etapa en curso y mantener las dependencias al mínimo.
- No declarar una función terminada sin verificación. Si algo no puede verificarse, indicarlo con claridad.

## Diseño

Crear una interfaz consistente y profesional, con navegación intuitiva, sidebar, dashboard, tablas, formularios, diálogos, iconos, feedback, alertas y confirmaciones. Optimizar la pantalla de venta para velocidad y uso con teclado.

## Flujo de trabajo

1. Lee estas instrucciones y los documentos de `docs/` pertinentes; inspecciona el código y el estado Git antes de editar.
2. Sigue únicamente la etapa solicitada por el prompt actual; no avances a etapas posteriores.
3. Implementa sobre el repositorio, preservando lo existente y sin reconstruir archivos innecesariamente.
4. Tras cada bloque significativo, ejecuta `cargo check` y las pruebas Rust relevantes, corrigiendo errores antes de continuar.
5. Al cerrar una etapa, verifica integración, actualiza `docs/PROGRESS.md` y `docs/PLAN.md`, registra decisiones importantes en `docs/DECISIONS.md` y conserva la arquitectura en `docs/ARCHITECTURE.md`.
6. Informa qué funciona, qué falta, qué no se pudo verificar y los comandos para ejecutar o probarlo.

No solicites confirmación para decisiones técnicas menores. Pide aclaración solo cuando falte información que impida implementar correctamente la etapa solicitada.

## Alcance funcional previsto

El producto contempla inicio de sesión y roles, dashboard, productos, categorías/subcategorías, imágenes, inventario/movimientos, POS, lector de códigos, pagos y caja, tickets, historial, devoluciones, reportes, análisis y recomendaciones. El catálogo académico requiere 400 productos, 20 categorías, al menos dos subcategorías por categoría e imágenes para todos los productos. Porta y verifica toda esta funcionalidad en Rust; no sustituyas persistencia por datos ficticios. Las sesiones UX/entrevistas reales solo se registran cuando se ejecuten.
