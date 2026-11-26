package mx.com.bienestarpos.integration;

import mx.com.bienestarpos.config.DatabaseConnection;
import mx.com.bienestarpos.config.DatabaseInitializer;
import mx.com.bienestarpos.dao.impl.SqliteUserAdministrationDao;
import mx.com.bienestarpos.dao.impl.SqliteUserDao;
import mx.com.bienestarpos.model.User;
import mx.com.bienestarpos.model.UserSearchFilter;
import mx.com.bienestarpos.service.AuthenticationService;
import mx.com.bienestarpos.util.CurrentSession;
import mx.com.bienestarpos.util.PasswordHasher;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

@Tag("integration")
class SqliteUserNullableStateIntegrationTest {
    @TempDir Path tempDir;

    @Test void treatsLegacyNullStateAsInactiveAndAllowsExplicitReactivation() throws Exception {
        System.setProperty("bienestarpos.db.path", tempDir.resolve("nullable-state.db").toString());
        String adminHash = PasswordHasher.hash("administrator-password".toCharArray());
        String cashierHash = PasswordHasher.hash("cashier-password-01".toCharArray());
        try {
            try (var connection = DatabaseConnection.getConnection(); var statement = connection.createStatement()) {
                statement.execute("CREATE TABLE app_user(id INTEGER PRIMARY KEY AUTOINCREMENT, username TEXT NOT NULL COLLATE NOCASE UNIQUE, password_hash TEXT NOT NULL, display_name TEXT NOT NULL, role TEXT NOT NULL CHECK(role IN ('ADMIN','CAJERO')), active INTEGER DEFAULT 1, created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP)");
                try (var insert = connection.prepareStatement("INSERT INTO app_user(username,password_hash,display_name,role,active) VALUES(?,?,?,?,?)")) {
                    insert.setString(1, "admin"); insert.setString(2, adminHash); insert.setString(3, "Admin Uno"); insert.setString(4, "ADMIN"); insert.setInt(5, 1); insert.executeUpdate();
                    insert.setString(1, "nullstate"); insert.setString(2, cashierHash); insert.setString(3, "Cajero Nulo"); insert.setString(4, "CAJERO"); insert.setNull(5, java.sql.Types.INTEGER); insert.executeUpdate();
                    insert.setString(1, "inactive"); insert.setString(2, cashierHash); insert.setString(3, "Cajero Inactivo"); insert.setString(4, "CAJERO"); insert.setInt(5, 0); insert.executeUpdate();
                }
            }
            DatabaseInitializer.initialize();
            CurrentSession.start(new User(1, "admin", "Admin Uno", "ADMIN"));
            var dao = new SqliteUserAdministrationDao();
            var all = dao.findUsers(new UserSearchFilter(null, null, null));
            assertEquals(3, all.size());
            assertFalse(all.stream().filter(u -> u.username().equals("nullstate")).findFirst().orElseThrow().active());
            assertFalse(all.stream().filter(u -> u.username().equals("inactive")).findFirst().orElseThrow().active());
            assertEquals(2, dao.findUsers(new UserSearchFilter(null, null, false)).size(),
                    "El filtro de inactivos incluye NULL legado de forma segura, sin modificar el dato.");

            assertTrue(new AuthenticationService(new SqliteUserDao()).authenticate("nullstate", "cashier-password-01".toCharArray()).isEmpty());
            dao.setActive(2, true, 1);
            var reactivated = dao.findUsers(new UserSearchFilter("nullstate", null, true));
            assertEquals(1, reactivated.size());
            assertTrue(reactivated.getFirst().active());
            assertTrue(new AuthenticationService(new SqliteUserDao()).authenticate("nullstate", "cashier-password-01".toCharArray()).isPresent());
        } finally {
            CurrentSession.clear();
            System.clearProperty("bienestarpos.db.path");
        }
    }
}
