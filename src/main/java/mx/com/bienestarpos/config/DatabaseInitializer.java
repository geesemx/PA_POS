package mx.com.bienestarpos.config;

import mx.com.bienestarpos.exception.DatabaseInitializationException;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;

public final class DatabaseInitializer {
    private DatabaseInitializer() { }

    public static void initialize() {
        try {
            String url = DatabaseConfig.jdbcUrl();
            Path path = Path.of(url.substring("jdbc:sqlite:".length()));
            if (path.getParent() != null) Files.createDirectories(path.getParent());
            try (var connection = DatabaseConnection.getConnection(); var statement = connection.createStatement()) {
                statement.execute("""
                    CREATE TABLE IF NOT EXISTS app_user (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        username TEXT NOT NULL COLLATE NOCASE UNIQUE,
                        password_hash TEXT NOT NULL,
                        display_name TEXT NOT NULL,
                        role TEXT NOT NULL CHECK (role IN ('ADMIN', 'CAJERO')),
                        active INTEGER NOT NULL DEFAULT 1 CHECK (active IN (0, 1)),
                        created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
                    )
                    """);
                statement.execute("""
                    CREATE TABLE IF NOT EXISTS app_setting (
                        setting_key TEXT PRIMARY KEY,
                        setting_value TEXT NOT NULL,
                        updated_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
                    )
                    """);
                statement.execute("INSERT OR IGNORE INTO app_setting(setting_key, setting_value) VALUES ('schema_version', '1')");
                try (var query = statement.executeQuery("PRAGMA quick_check")) {
                    if (!query.next() || !"ok".equalsIgnoreCase(query.getString(1))) {
                        throw new SQLException("SQLite quick_check detectó una base de datos inconsistente.");
                    }
                }
            }
        } catch (Exception exception) {
            throw new DatabaseInitializationException("No fue posible inicializar la base de datos SQLite.", exception);
        }
    }
}
