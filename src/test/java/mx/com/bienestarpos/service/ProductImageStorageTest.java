package mx.com.bienestarpos.service;

import mx.com.bienestarpos.util.ProductImageStorage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

@Tag("unit")
class ProductImageStorageTest {
    @TempDir Path tempDir;

    @Test void storesImagesUnderManagedDataPathAndDeletesThem() throws Exception {
        Path source = tempDir.resolve("source.png");
        Files.copy(Path.of("src/main/resources/images/product-placeholder.png"), source);
        ProductImageStorage storage = new ProductImageStorage(tempDir.resolve("app-data"));
        String relative = storage.store(source);
        Path stored = tempDir.resolve("app-data").resolve(relative);
        assertTrue(relative.startsWith("images/products/"));
        assertTrue(Files.exists(stored));
        storage.deleteManaged(relative);
        assertFalse(Files.exists(stored));
    }

    @Test void rejectsFilesThatOnlyHaveAnImageExtension() throws Exception {
        Path source = tempDir.resolve("not-an-image.jpg");
        Files.writeString(source, "not a jpeg");
        ProductImageStorage storage = new ProductImageStorage(tempDir.resolve("app-data"));
        assertThrows(IllegalArgumentException.class, () -> storage.store(source));
    }
}
