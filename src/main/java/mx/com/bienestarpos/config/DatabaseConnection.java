package mx.com.bienestarpos.config;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/** Punto único de integración JDBC temporal. Sustituir/adaptar aquí si se entrega la conexión del profesor. */
public final class DatabaseConnection {
    private DatabaseConnection() { }

    public static Connection getConnection() throws SQLException {
        Connection connection = DriverManager.getConnection(DatabaseConfig.jdbcUrl());
        try (var statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
            statement.execute("PRAGMA busy_timeout = 5000");
        }
        return connection;
    }
}
