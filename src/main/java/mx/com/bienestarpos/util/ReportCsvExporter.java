package mx.com.bienestarpos.util;

import mx.com.bienestarpos.model.GeneratedReport;
import mx.com.bienestarpos.model.ReportRow;

import java.nio.charset.StandardCharsets;

/** Exports the exact persisted rows used by the Jasper preview to a spreadsheet-friendly CSV. */
public final class ReportCsvExporter {
    private static final char BOM = '\uFEFF';

    private ReportCsvExporter() { }

    public static byte[] export(GeneratedReport report) {
        if (report == null) throw new IllegalArgumentException("Genera un reporte antes de exportar a CSV.");
        StringBuilder csv = new StringBuilder().append(BOM)
                .append("Concepto,Detalle,Cantidad,Importe (MXN)\r\n");
        for (ReportRow row : report.rows()) {
            csv.append(cell(row.item())).append(',')
                    .append(cell(row.detail())).append(',')
                    .append(cell(row.quantity() == null ? "" : row.quantity().toPlainString())).append(',')
                    .append(cell(row.amount() == null ? "" : row.amount().toPlainString())).append("\r\n");
        }
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static String cell(String value) {
        if (value == null) return "";
        boolean quote = value.indexOf(',') >= 0 || value.indexOf('"') >= 0
                || value.indexOf('\r') >= 0 || value.indexOf('\n') >= 0;
        String escaped = value.replace("\"", "\"\"");
        return quote ? '"' + escaped + '"' : escaped;
    }
}
