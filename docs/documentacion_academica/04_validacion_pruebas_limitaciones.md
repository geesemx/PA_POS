# 04. Validación, pruebas y limitaciones

## 1. Estrategia de validación

La evidencia descrita proviene de código y pruebas automatizadas del checkout. Las pruebas de aceptación de usuarios, evaluación de campo y operación del negocio están pendientes. Los criterios de las tablas RF/RNF son propuestas de aceptación repetibles.

### 1.1 Niveles de prueba

| Nivel | Objetivo | Componentes/evidencia del checkout |
|---|---|---|
| Unitario | Verificar reglas aisladas sin persistencia del sistema. | Carrito, cálculo y redondeo `BigDecimal`, pago en efectivo/cambio, hash, almacenamiento/exportación y chequeos estructurales de recursos. |
| Integración | Verificar servicios/DAO contra componentes reales y base de datos temporal. | Productos, categorías, subcategorías, persistencia JDBC/DAO, inventario, venta, devolución, rollbacks, seed, reportes Jasper y análisis. |
| Recurso/estructura | Revisar existencia y coherencia estática de FXML/CSS/controladores. | `FxmlResourcesTest`; no carga las vistas a través del toolkit JavaFX. |
| Aceptación/UX | Comprobar tareas, eficacia, errores, satisfacción y accesibilidad con usuarios representativos. | No ejecutada; requiere participantes y equipo real. Formato en etapa 9F. |
| Rendimiento | Medir tiempos y capacidad en carga acordada. | No ejecutada; no hay umbrales de aceptación aprobados. |

### 1.2 Aislamiento e integridad de datos

Las pruebas de integración configuran `bienestarpos.db.path` a una ubicación temporal gestionada por JUnit (`@TempDir`) e inicializan un esquema SQLite nuevo. El seed de catálogo también se ejecuta contra una conexión/base temporal y escribe sus recursos bajo un directorio de prueba. Por diseño las pruebas no usan la base por defecto `data/bienestarpos.db`. Los comprobantes/exportaciones de tests viven en carpetas temporales.

### 1.3 Ejecución reproducible

Desde la raíz del repositorio con JDK 21+ y Maven:

```bash
# Suite completa
mvn test

# Solo unitarias
mvn -Punit-tests test

# Solo integración (SQLite temporal y JasperReports)
mvn -Pintegration-tests test

# Compilación limpia, pruebas y artefacto
mvn clean package
```

Las pruebas de integración pueden producir warnings de carga nativa de SQLite/JDK; en el último resultado no fueron fallos. Para ejecutar la UI y hacer aceptación gráfica se necesita una sesión de escritorio JavaFX con display accesible.

## 2. Evidencia existente

**Última ejecución documentada para etapa 9C (2026-11-26):** `mvn clean package` — BUILD SUCCESS; 48 pruebas, 0 fallas, 0 errores y 0 omitidas. Separación: `mvn -Punit-tests test` ejecutó 17 pruebas; `mvn -Pintegration-tests test` ejecutó 31.

| Dominio | Verificación implementada |
|---|---|
| Catálogo | CRUD/persistencia, nombres/códigos/barcodes únicos, búsquedas, relación de subcategoría, bajas lógicas y validaciones. DAO directo comprueba mapeo JDBC y búsqueda con `%` literal. |
| Inventario | Entrada, salida, ajustes positivos/negativos, usuario, saldos, rechazo de stock negativo, filtros e inmutabilidad. |
| POS | Carrito, fusión de lecturas repetidas, cantidades, descuentos, subtotal/total y límites; checkout real, efectivo, cambio, stock, movimiento, folio, idempotencia y rollback inducido. |
| Devoluciones | Devolución parcial y total, saldo remanente, disposiciones reintegro/descarte, motivo, movimiento y rollback inducido. |
| Reportes | Las 16 definiciones se compilan/llenan desde SQL y SQLite de prueba, filtros, PNG de preview, PDF y CSV; el estado vacío no inventa líneas. |
| Análisis | Consulta de ventas/devoluciones/stock desde SQLite, totales, intervalo completo/incompleto, cobertura, recomendación y datos limitados. |
| Catálogo 9A/9B | Reejecución de seed sin duplicados, 20 categorías, 40 subcategorías, 400 productos, relaciones y rutas de 20 ilustraciones locales decodificables con ImageIO. |
| Recursos UI | Revisión estructural de FXML, IDs/manejadores, CSS y existencia de recursos en classpath. |

La suite se ha extendido por etapa; el número total no significa cobertura completa de cada combinación de datos ni constituye certificación de calidad.

## 3. Incidencias de prueba corregidas

Durante la adición de la integración directa de `SqliteProductDao`, una primera expectativa usó `BigDecimal.equals` entre `10.00` y el valor leído de SQLite como `10`. La diferencia era de escala, no de valor almacenado. Se cambió la aserción a `compareTo` numérico; la prueba y la suite final pasaron. No se reprodujo un defecto de producción a partir de ese evento.

## 4. Pruebas que no se pudieron ejecutar

- **FXMLLoader/controles JavaFX en sesión gráfica:** pendiente. El entorno reportó falta de pipeline/toolkit gráfico y no dispone de un display utilizable; las pruebas existentes inspeccionan estructura y recursos, no validan la creación de controles.
- **QA visual de pantallas y diálogos:** pendiente de escritorio accesible y usuarios.
- **Lectores, impresoras y periféricos reales:** no disponibles en este entorno.
- **Rendimiento/carga:** no hay equipo, volumen representativo ni umbrales acordados.
- **Seguridad/recuperación operacional:** no se ha realizado pentest, auditoría de permisos, prueba de respaldo/restauración ni prueba de recuperación ante corrupción.

No existen pruebas marcadas como omitidas en la última suite de Maven. Los puntos anteriores son escenarios no disponibles/no ejecutados, no pruebas que hayan pasado.

## 5. Limitaciones conocidas del producto y la evidencia

1. No se han levantado entrevistas ni procesos actuales de una tienda identificada; el contexto de negocio es una tienda de abarrotes mexicana como objetivo académico.
2. El Dashboard no cuenta con validación de indicadores contra operación real y conserva estados vacíos/no disponibles.
3. Administración de usuarios/permisos, configuración avanzada, pagos tarjeta/transferencia y backup/restauración no se consideran completos.
4. El precio de venta se utiliza como importe cobrado sin cálculo fiscal; `tax_mode=NONE` no representa asesoría ni obligación tributaria.
5. Las imágenes seed son ilustraciones compartidas por categoría, no fotografías de cada producto.
6. La asignación de categoría en reportes históricos usa la clasificación actual del producto porque no existe snapshot de categoría en líneas históricas.
7. No se ha validado la interfaz en diferentes resoluciones, sistemas operativos, lectores, impresoras, accesibilidad ni con usuarios finales.
8. No hay una declaración de certificación ISO, nivel de madurez o evaluación formal de conformidad.

## 6. Trazabilidad

Para revisión por requisito: consultar el identificador RF/RNF en [01. Contexto y requisitos](01_contexto_y_requisitos.md), cotejar su estado con los módulos de `src/main`, y revisar pruebas en `src/test/java`. La etapa 9E añadirá diagramas; no se incluyen diagramas UML en esta subetapa.
