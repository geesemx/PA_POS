package mx.com.bienestarpos.config;

import java.nio.file.Path;

/** Configuración provisional aislada; reemplazable por el adaptador JDBC del profesor. */
public final class DatabaseConfig {
    private static final String PROPERTY = "bienestarpos.db.path";
    private static final String DEFAULT_PATH = "data/bienestarpos.db";

    private DatabaseConfig() { }

    public static String jdbcUrl() {
        Path path = Path.of(System.getProperty(PROPERTY, DEFAULT_PATH)).toAbsolutePath().normalize();
        return "jdbc:sqlite:" + path;
    }
}
