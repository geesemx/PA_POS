# Progreso real

## Estado inicial — 2026-11-24

- El directorio de trabajo `/home/juangs/Projects/BienestarPOS` no contiene código fuente, `pom.xml`, README ni estructura de aplicación visible.
- El directorio `.git` existe, pero está vacío; `git status` no reconoce el directorio como repositorio Git válido.
- No se encontraron archivos `AGENTS.md` en los proyectos inspeccionados bajo `/home/juangs/Projects`.
- Se creó `AGENTS.md` y la documentación de control solicitada (`PLAN.md`, `PROGRESS.md`, `DECISIONS.md`, `ARCHITECTURE.md`).
- No se compilaron ni ejecutaron pruebas porque no hay proyecto Maven o código que compilar en esta ubicación.
- No hay funcionalidad de aplicación implementada o verificada en este checkout.

## Etapa 1 — Fundamentos del POS — 2026-11-24

- Proyecto Maven configurado para compilar con release 21, JavaFX 21, FXML, SQLite JDBC y JUnit 5. El entorno tiene OpenJDK 25.0.5 y Maven 3.9.11.
- No se encontraron clases de conexión del profesor. Se implementó un proveedor provisional aislado en `config/DatabaseConfig` y `config/DatabaseConnection`.
- SQLite se inicializa en `data/bienestarpos.db` (configurable por propiedad JVM) con tablas `app_user` y `app_setting`, claves foráneas activadas y `quick_check`.
- Se implementó login con hash PBKDF2, layout principal con sidebar/navegación, manejo visible de excepciones y CSS centralizado.
- Se creó README con comandos `mvn test` y `mvn javafx:run`.
- Verificación: `mvn test` — BUILD SUCCESS; 3 pruebas ejecutadas, 0 fallas/errores. Cubren creación de esquema/conexión, verificación del hash, XML de FXML y presencia de CSS.
- No se pudo validar el arranque visual de JavaFX ni cargar controles con `FXMLLoader`: aunque existe variable `DISPLAY=:0`, GTK reporta `Unable to open DISPLAY` y no está disponible `xvfb-run`. La validación FXML automatizada es estructural, no una carga del toolkit.
- La aplicación no crea usuario demo ni tiene todavía flujo de alta/inicialización de usuario; por ello el login no puede completarse hasta que se incorpore una cuenta por un mecanismo seguro en etapa posterior.
- `.git` estaba vacío y el directorio no era reconocido como repositorio válido; se dejó pendiente inicializar Git dentro del workspace (no se importó historial externo).

## Etapas

| Etapa | Estado | Evidencia / limitaciones |
|---|---|---|
| Base documental y contexto | Completada | Archivos de instrucciones y documentación creados; inspección de archivos realizada. |
| Etapa 1: fundamentos JavaFX/Maven/JDBC/SQLite | Implementada; prueba visual pendiente | Compila y pasan 3 pruebas. Arranque gráfico no verificable por display no accesible; no existe alta de usuario inicial. |

## Próxima verificación

Comandos documentados en `README.md`: `mvn test` y `mvn javafx:run`. Ejecutar el segundo en un escritorio con display accesible y resolver la provisión segura del usuario inicial antes de declarar verificado el inicio de sesión completo.
