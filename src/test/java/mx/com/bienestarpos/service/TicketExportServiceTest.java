package mx.com.bienestarpos.service;

import mx.com.bienestarpos.model.PaymentMethod;
import mx.com.bienestarpos.model.PricedSaleLine;
import mx.com.bienestarpos.model.SaleReceipt;
import mx.com.bienestarpos.util.ReceiptRenderer;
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
class TicketExportServiceTest {
    @TempDir Path tempDir;

    @Test void rendersAndExportsPrintableTicketWithEscapedProductNames() throws Exception {
        var line = new PricedSaleLine(1, "P-1", "Arroz <especial>", new BigDecimal("2"), new BigDecimal("15.00"),
                new BigDecimal("10"), new BigDecimal("30.00"), new BigDecimal("3.00"), new BigDecimal("27.00"));
        var receipt = new SaleReceipt(1, "BPOS-20261124-ABC12345", LocalDateTime.of(2026, 11, 24, 12, 0),
                "cajera", "Cajera", List.of(line), new BigDecimal("30.00"), new BigDecimal("3.00"),
                new BigDecimal("27.00"), PaymentMethod.CASH, new BigDecimal("30.00"), new BigDecimal("3.00"));

        String html = ReceiptRenderer.asHtml(receipt);
        assertTrue(html.contains("@page{size:80mm auto"));
        assertTrue(html.contains("Arroz &lt;especial&gt;"));
        assertFalse(html.contains("Arroz <especial>"));
        assertTrue(ReceiptRenderer.asText(receipt).contains("¡Gracias por tu compra!"));

        Path exported = new TicketExportService().exportHtml(receipt, tempDir.resolve("nested/ticket.html"));
        assertTrue(Files.isRegularFile(exported));
        assertEquals(html, Files.readString(exported));
        assertThrows(IllegalArgumentException.class, () -> new TicketExportService().exportHtml(receipt, tempDir.resolve("ticket.pdf")));
    }
}
