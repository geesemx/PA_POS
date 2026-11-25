package mx.com.bienestarpos.util;

import javafx.scene.image.Image;
import javafx.stage.FileChooser;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

public class ProductImageStorage {
    private static final Set<String> EXTENSIONS = Set.of("png", "jpg", "jpeg", "gif", "webp");
    private static final long MAX_BYTES = 8 * 1024 * 1024;
    private final Path dataRoot;
    private final Path imageDirectory;

    public ProductImageStorage() { this(Path.of(System.getProperty("bienestarpos.data.dir", "data"))); }
    public ProductImageStorage(Path dataRoot) {
        this.dataRoot = dataRoot.toAbsolutePath().normalize();
        this.imageDirectory = this.dataRoot.resolve("images").resolve("products");
    }

    public FileChooser chooser() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Seleccionar imagen del producto");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Imágenes", "*.png", "*.jpg", "*.jpeg", "*.gif", "*.webp"));
        return chooser;
    }

    public Image preview(Path source) {
        validate(source);
        Image image = new Image(source.toUri().toString(), 240, 180, true, true, false);
        if (image.isError() || image.getWidth() <= 0 || image.getHeight() <= 0) throw new IllegalArgumentException("El archivo seleccionado no es una imagen válida.");
        return image;
    }

    public String store(Path source) throws IOException {
        validate(source);
        Files.createDirectories(imageDirectory);
        String extension = extension(source);
        Path destination = imageDirectory.resolve(UUID.randomUUID() + "." + extension);
        Files.copy(source, destination);
        return dataRoot.relativize(destination).toString().replace('\\', '/');
    }

    public void deleteManaged(String relativePath) throws IOException {
        if (relativePath == null || relativePath.isBlank()) return;
        Path path = dataRoot.resolve(relativePath).normalize();
        if (path.startsWith(imageDirectory) && Files.exists(path)) Files.delete(path);
    }

    private void validate(Path source) {
        if (source == null || !Files.isRegularFile(source)) throw new IllegalArgumentException("Selecciona un archivo de imagen válido.");
        if (!EXTENSIONS.contains(extension(source))) throw new IllegalArgumentException("Formato no permitido. Usa PNG, JPG, GIF o WEBP.");
        try {
            if (Files.size(source) > MAX_BYTES) throw new IllegalArgumentException("La imagen no puede superar 8 MB.");
            if (!hasValidSignature(source, extension(source))) throw new IllegalArgumentException("El contenido del archivo no coincide con un formato de imagen permitido.");
        } catch (IOException e) { throw new IllegalArgumentException("No se pudo leer la imagen seleccionada.", e); }
    }

    private boolean hasValidSignature(Path source, String extension) throws IOException {
        try (InputStream input = Files.newInputStream(source)) {
            byte[] header = input.readNBytes(12);
            return switch (extension) {
                case "png" -> header.length >= 8 && (header[0] & 0xff) == 0x89 && header[1] == 'P' && header[2] == 'N' && header[3] == 'G' && header[4] == 0x0d && header[5] == 0x0a && header[6] == 0x1a && header[7] == 0x0a;
                case "jpg", "jpeg" -> header.length >= 3 && (header[0] & 0xff) == 0xff && (header[1] & 0xff) == 0xd8 && (header[2] & 0xff) == 0xff;
                case "gif" -> header.length >= 6 && new String(header, 0, 6, java.nio.charset.StandardCharsets.US_ASCII).matches("GIF8[79]a");
                case "webp" -> header.length >= 12 && new String(header, 0, 4, java.nio.charset.StandardCharsets.US_ASCII).equals("RIFF") && new String(header, 8, 4, java.nio.charset.StandardCharsets.US_ASCII).equals("WEBP");
                default -> false;
            };
        }
    }

    private String extension(Path path) {
        String name = path.getFileName().toString();
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }
}
