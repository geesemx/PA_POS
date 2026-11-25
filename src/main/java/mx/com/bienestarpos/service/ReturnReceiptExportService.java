package mx.com.bienestarpos.service;

import mx.com.bienestarpos.model.ReturnReceipt;
import mx.com.bienestarpos.util.ReturnReceiptRenderer;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

public class ReturnReceiptExportService {
    public Path exportHtml(ReturnReceipt receipt, Path destination) throws IOException {
        if (receipt == null || destination == null) throw new IllegalArgumentException("Se necesita un comprobante y una ubicación de destino.");
        String name = destination.getFileName().toString(); int dot = name.lastIndexOf('.');
        String extension = dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
        if (!java.util.Set.of("html", "htm").contains(extension)) throw new IllegalArgumentException("El comprobante debe exportarse como archivo HTML.");
        Path target = destination.toAbsolutePath().normalize();
        if (target.getParent() != null) Files.createDirectories(target.getParent());
        Files.writeString(target, ReturnReceiptRenderer.asHtml(receipt), StandardCharsets.UTF_8);
        return target;
    }
}
