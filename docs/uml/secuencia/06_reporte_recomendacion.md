# Secuencias: reporte y recomendación

## Reporte

```mermaid
sequenceDiagram
    actor Usuario
    participant RC as ReportsController
    participant Task as JavaFX Task
    participant RS as ReportService
    participant RD as ReportDao
    participant SRD as SqliteReportDao
    participant DB as SQLite
    participant Preview as ReportPreviewRenderer

    Usuario->>RC: seleccionar reporte/filtros y generate()
    RC->>RC: selectedFilter()
    RC->>Task: crear tarea
    Task->>RS: generate(definition, filter)
    RS->>RD: query(definition, filter)
    RD->>SRD: query(...)
    SRD->>DB: SQL del recurso con parámetros
    DB-->>SRD: filas persistidas
    SRD-->>RD: List~ReportRow~
    RD-->>RS: List~ReportRow~
    RS->>RS: compilar JRXML si no está en caché y llenar JasperPrint
    RS-->>Task: GeneratedReport
    Task-->>RC: éxito de tarea
    RC->>Preview: renderPngPages(document, scale)
    Preview-->>RC: páginas PNG para vista previa
    RC-->>Usuario: mostrar resultado
    opt exportación PDF solicitada
        Usuario->>RC: exportPdf()
        RC->>RS: exportPdf(lastGenerated)
        RS-->>RC: byte[] PDF
        RC-->>Usuario: guardar archivo PDF
    end
```

## Recomendación local de reabastecimiento

```mermaid
sequenceDiagram
    actor Usuario
    participant AC as AnalyticsController
    participant AS as AnalyticsService
    participant AD as AnalyticsDao
    participant SAD as SqliteAnalyticsDao
    participant DB as SQLite

    Usuario->>AC: seleccionar periodo y analyze()
    AC->>AS: analyze(AnalyticsFilter)
    AS->>AD: load(filter)
    AD->>SAD: load(filter)
    SAD->>DB: consultar ventas, devoluciones, productos, stock y mínimos
    DB-->>SAD: AnalyticsRawData
    SAD-->>AD: AnalyticsRawData
    AD-->>AS: AnalyticsRawData
    AS->>AS: calcular promedio/cobertura/sugerencia según periodo
    Note over AS: Sin intervalo completo marca base limitada y solo contrasta contra stock mínimo
    AS-->>AC: AnalyticsSnapshot con ProductAnalysis
    AC->>AC: render(snapshot)
    AC-->>Usuario: indicadores, tendencia, alertas y recomendaciones
```

El módulo no invoca API externa ni un proveedor IA. La recomendación se calcula en `AnalyticsService` con existencias y ventas reales que devuelve `SqliteAnalyticsDao`.
