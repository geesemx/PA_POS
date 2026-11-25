package mx.com.bienestarpos.model;

import net.sf.jasperreports.engine.JasperPrint;

import java.util.List;

public record GeneratedReport(ReportDefinition definition, JasperPrint document, List<ReportRow> rows) {
    public GeneratedReport { rows = List.copyOf(rows); }
}
