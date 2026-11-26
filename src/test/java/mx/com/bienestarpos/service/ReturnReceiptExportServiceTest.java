package mx.com.bienestarpos.service;

import mx.com.bienestarpos.model.ReturnDisposition;
import mx.com.bienestarpos.model.ReturnReceipt;
import mx.com.bienestarpos.model.ReturnReceiptLine;
import mx.com.bienestarpos.util.ReturnReceiptRenderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@Tag("unit")
class ReturnReceiptExportServiceTest {
    @TempDir Path tempDir;

    @Test void rendersAndExportsAuditableReturnReceipt() throws Exception {
        var line = new ReturnReceiptLine("P-1", "Harina <integral>", BigDecimal.ONE, new BigDecimal("15.00"), BigDecimal.ZERO, new BigDecimal("15.00"), ReturnDisposition.DISCARD);
        var receipt = new ReturnReceipt(1, "DEV-20261124-ABC12345", "BPOS-20261124-DEF12345", LocalDateTime.of(2026, 11, 24, 13, 0), "cajera", "Cajera", "Empaque <abierto>", List.of(line), new BigDecimal("15.00"));
        String html = ReturnReceiptRenderer.asHtml(receipt);
        assertTrue(html.contains("Harina &lt;integral&gt;"));
        assertTrue(html.contains("&lt;abierto&gt;"));
        assertTrue(html.contains("No reintegrar al inventario"));
        assertTrue(ReturnReceiptRenderer.asText(receipt).contains("Venta original: " + receipt.originalSaleFolio()));
        Path output = new ReturnReceiptExportService().exportHtml(receipt, tempDir.resolve("proof/return.html"));
        assertEquals(html, Files.readString(output));
        assertThrows(IllegalArgumentException.class, () -> new ReturnReceiptExportService().exportHtml(receipt, tempDir.resolve("return.txt")));
    }
}
