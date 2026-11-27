package mx.com.bienestarpos.unit;

import mx.com.bienestarpos.model.GeneratedReport;
import mx.com.bienestarpos.model.ReportDefinition;
import mx.com.bienestarpos.model.ReportRow;
import mx.com.bienestarpos.util.ReportCsvExporter;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ReportCsvExporterTest {
    @Test void quotesCommasQuotesAndNewlinesAndKeepsNumericCellsMachineReadable() {
        GeneratedReport report = new GeneratedReport(ReportDefinition.SALES_PERIOD, null, List.of(
                new ReportRow("Arroz, " + "\"Extra\"", "Línea 1\nLínea 2", new BigDecimal("1.50"), new BigDecimal("25.00"))));

        String csv = new String(ReportCsvExporter.export(report), StandardCharsets.UTF_8);
        assertTrue(csv.startsWith("\uFEFFConcepto,Detalle,Cantidad,Importe (MXN)\r\n"));
        assertTrue(csv.contains("\"Arroz, \"\"Extra\"\"\",\"Línea 1\nLínea 2\",1.50,25.00\r\n"));
        assertThrows(IllegalArgumentException.class, () -> ReportCsvExporter.export(null));
    }
}
