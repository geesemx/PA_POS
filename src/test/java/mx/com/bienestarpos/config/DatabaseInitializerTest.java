package mx.com.bienestarpos.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

class DatabaseInitializerTest {
    @TempDir Path tempDir;

    @Test void createsInitialSchemaAndCanConnect() throws Exception {
        System.setProperty("bienestarpos.db.path", tempDir.resolve("test.db").toString());
        try {
            DatabaseInitializer.initialize();
            try (var connection = DatabaseConnection.getConnection(); var statement = connection.createStatement()) {
                try (var result = statement.executeQuery("SELECT COUNT(*) FROM app_setting WHERE setting_key = 'schema_version'")) {
                    assertTrue(result.next());
                    assertEquals(1, result.getInt(1));
                }
                try (var result = statement.executeQuery("SELECT COUNT(*) FROM app_user")) {
                    assertTrue(result.next());
                    assertEquals(0, result.getInt(1));
                }
                try (var result = statement.executeQuery("SELECT setting_value FROM app_setting WHERE setting_key='schema_version'")) {
                    assertTrue(result.next());
                    assertEquals("4", result.getString(1));
                }
                try (var result = statement.executeQuery("SELECT COUNT(*) FROM sqlite_master WHERE type='table' AND name IN ('category','subcategory','product','inventory_movement','sale','sale_line','sale_payment')")) {
                    assertTrue(result.next());
                    assertEquals(7, result.getInt(1));
                }
            }
        } finally {
            System.clearProperty("bienestarpos.db.path");
        }
    }
}
