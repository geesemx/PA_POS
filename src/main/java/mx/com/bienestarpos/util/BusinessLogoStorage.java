package mx.com.bienestarpos.util;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/** Copia el logo a almacenamiento local administrado y retorna una ruta relativa a bienestarpos.data.dir. */
public class BusinessLogoStorage {
    private static final Set<String> EXTENSIONS = Set.of("png", "jpg", "jpeg");
    private final Path root;
    public BusinessLogoStorage() { this(Path.of(System.getProperty("bienestarpos.data.dir", "data"))); }
    public BusinessLogoStorage(Path root) { this.root = root.toAbsolutePath().normalize(); }

    public String store(Path source) throws IOException {
        if (source == null || !Files.isRegularFile(source)) throw new IllegalArgumentException("Selecciona un archivo de imagen existente.");
        String name = source.getFileName().toString(); int dot = name.lastIndexOf('.');
        String extension = dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
        if (!EXTENSIONS.contains(extension)) throw new IllegalArgumentException("El logo debe ser PNG o JPG.");
        if (Files.size(source) <= 0 || Files.size(source) > 8L * 1024 * 1024) throw new IllegalArgumentException("El logo debe pesar entre 1 byte y 8 MB.");
        if (!validSignature(source, extension)) throw new IllegalArgumentException("El contenido no coincide con el formato de imagen indicado.");
        if (javax.imageio.ImageIO.read(source.toFile()) == null) throw new IllegalArgumentException("El archivo no contiene una imagen que pueda decodificarse.");
        Path directory = root.resolve("images/business"); Files.createDirectories(directory);
        Path destination = directory.resolve("logo-" + UUID.randomUUID() + "." + ("jpeg".equals(extension) ? "jpg" : extension));
        Files.copy(source, destination);
        return root.relativize(destination).toString().replace('\\', '/');
    }

    private boolean validSignature(Path source, String extension) throws IOException {
        try (InputStream input = Files.newInputStream(source)) {
            byte[] h = input.readNBytes(8);
            if ("png".equals(extension)) return h.length == 8 && (h[0] & 0xff) == 0x89 && h[1]=='P' && h[2]=='N' && h[3]=='G' && h[4]==0x0d && h[5]==0x0a && h[6]==0x1a && h[7]==0x0a;
            return h.length >= 3 && (h[0] & 0xff)==0xff && (h[1] & 0xff)==0xd8 && (h[2] & 0xff)==0xff;
        }
    }
}
