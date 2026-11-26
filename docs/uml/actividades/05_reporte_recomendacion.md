# Actividades: reporte y recomendación

## Generar reporte

```mermaid
flowchart TD
    A([Inicio]) --> B[ReportsController selecciona ReportDefinition y filtros]
    B --> C[ReportService.generate]
    C --> D[Validar rango y filtros]
    D --> E{Filtros válidos}
    E -- No --> F[Mostrar error]
    F --> Z([Fin])
    E -- Sí --> G[ReportDao.query con ReportFilter]
    G --> H[SqliteReportDao ejecuta SQL del recurso con JDBC]
    H --> I[Compilar o reutilizar JRXML y llenar JasperPrint]
    I --> J{¿Hay filas?}
    J -- Sí --> K[Mostrar vista previa mediante ReportPreviewRenderer]
    J -- No --> L[Mostrar informe válido sin filas ficticias]
    K --> M{¿Exportar PDF?}
    L --> M
    M -- No --> Z
    M -- Sí --> N[ReportService.exportPdf]
    N --> O[Guardar archivo PDF elegido]
    O --> Z
```

## Recomendar reabastecimiento

```mermaid
flowchart TD
    A([Inicio]) --> B[AnalyticsController.analyze con fechas seleccionadas]
    B --> C[AnalyticsService.analyze]
    C --> D[Validar orden de fechas]
    D --> E{Fechas válidas}
    E -- No --> F[Mostrar error]
    F --> Z([Fin])
    E -- Sí --> G[AnalyticsDao.load]
    G --> H[SqliteAnalyticsDao consulta ventas, devoluciones, stock y mínimo]
    H --> I{Periodo completo disponible}
    I -- No --> J[Marcar base limitada; no estimar cobertura]
    J --> K[Calcular faltante solo contra stock mínimo configurado]
    I -- Sí --> L[Calcular promedio diario y cobertura]
    L --> M[Calcular sugerencia para objetivo local de 14 días]
    K --> N[Construir AnalyticsSnapshot y ProductAnalysis]
    M --> N
    N --> O[Mostrar indicadores, tendencia y tabla de recomendación]
    O --> Z
```

El análisis no usa proveedor externo de IA ni presenta la cantidad sugerida como predicción infalible.
