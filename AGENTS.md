# Instrucciones permanentes del proyecto

## Contexto

Este repositorio desarrollará un punto de venta de escritorio para una tienda de abarrotes mexicana como proyecto integrador universitario. El sistema debe ser funcional, profesional, estable, mantenible y cumplir los requisitos académicos. Antes de cada etapa, inspecciona el estado actual del repositorio y conserva toda funcionalidad existente.

## Tecnologías y arquitectura obligatorias

- Java 21 o superior, JavaFX, FXML y CSS.
- Maven, JDBC y una base de datos relacional.
- JasperReports, JUnit y Git.
- Arquitectura MVC con capas Model, View, Controller, Service, DAO y Util.
- Usa `PreparedStatement` para el acceso a datos y transacciones con rollback en operaciones críticas.
- Los controladores coordinan la interfaz y los servicios; no contienen SQL ni reglas de negocio complejas. Las vistas FXML no contienen lógica de negocio y los DAO se limitan a persistencia.
- Si se encuentran clases de conexión proporcionadas por el profesor, úsalas sin reemplazarlas. Si no están disponibles, documenta una integración provisional aislada y fácil de adaptar.

No usar Swing, Spring, Hibernate, JPA, ORM, Java Web, arquitecturas distintas de MVC ni NetBeans GUI Builder. No inventar APIs o clases del profesor.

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
4. Tras cada bloque significativo, compila y ejecuta las pruebas relevantes, corrigiendo errores antes de continuar.
5. Al cerrar una etapa, verifica integración, actualiza `docs/PROGRESS.md` y `docs/PLAN.md`, registra decisiones importantes en `docs/DECISIONS.md` y conserva la arquitectura en `docs/ARCHITECTURE.md`.
6. Informa qué funciona, qué falta, qué no se pudo verificar y los comandos para ejecutar o probarlo.

No solicites confirmación para decisiones técnicas menores. Pide aclaración solo cuando falte información que impida implementar correctamente la etapa solicitada.

## Alcance funcional previsto

El producto final contempla inicio de sesión y roles, dashboard, productos, categorías y subcategorías, imágenes, inventario y movimientos, punto de venta y carrito, código de barras, pago en efectivo y cambio, tickets, historial, devoluciones, JasperReports y PDF, análisis de ventas y recomendaciones de reabastecimiento. El catálogo académico requiere 400 productos, 20 categorías, al menos dos subcategorías por categoría e imágenes para todos los productos. También se requieren UML, documentación, pruebas y la conversión de un módulo Java a Rust. Implementa esos elementos solo cuando una etapa posterior los solicite.
