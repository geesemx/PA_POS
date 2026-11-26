package mx.com.bienestarpos.service;

import mx.com.bienestarpos.model.SaleReceipt;
import mx.com.bienestarpos.util.ReceiptRenderer;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

public class TicketExportService {
    private final SettingsService settings;
    public TicketExportService() { this.settings = null; }
    public TicketExportService(SettingsService settings) { this.settings = java.util.Objects.requireNonNull(settings); }

    public Path exportHtml(SaleReceipt receipt, Path destination) throws IOException {
        if (receipt == null) throw new IllegalArgumentException("No hay un ticket para exportar.");
        if (destination == null || !java.util.Set.of("html", "htm").contains(extension(destination))) throw new IllegalArgumentException("El ticket debe exportarse como archivo HTML.");
        Path normalized = destination.toAbsolutePath().normalize();
        if (normalized.getParent() != null) Files.createDirectories(normalized.getParent());
        String html=settings==null?ReceiptRenderer.asHtml(receipt):ReceiptRenderer.asHtml(receipt,settings.ticketConfiguration());
        Files.writeString(normalized, html, StandardCharsets.UTF_8);
        return normalized;
    }
    private String extension(Path path) {
        String name = path.getFileName().toString(); int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }
}
