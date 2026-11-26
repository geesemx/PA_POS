package mx.com.bienestarpos.service;

import mx.com.bienestarpos.config.DatabaseInitializer;
import mx.com.bienestarpos.dao.impl.SqliteUserDao;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

@Tag("integration")
class FirstAdminSetupTest {
    @TempDir Path tempDir;
    private AuthenticationService authentication;

    @BeforeEach void setUp() {
        System.setProperty("bienestarpos.db.path", tempDir.resolve("users.db").toString());
        DatabaseInitializer.initialize();
        authentication = new AuthenticationService(new SqliteUserDao());
    }
    @AfterEach void tearDown() { System.clearProperty("bienestarpos.db.path"); }

    @Test void createsOnlyFirstAdminAndAuthenticatesIt() {
        assertFalse(authentication.hasAnyUsers());
        authentication.createFirstAdmin("admin1", "Administración", "clave-muy-segura".toCharArray());
        assertTrue(authentication.hasAnyUsers());
        assertTrue(authentication.authenticate("admin1", "clave-muy-segura".toCharArray()).isPresent());
        assertTrue(authentication.authenticate("admin1", "incorrecta".toCharArray()).isEmpty());
        assertThrows(IllegalStateException.class, () -> authentication.createFirstAdmin("admin2", "Otra persona", "otra-clave-segura".toCharArray()));
    }

    @Test void validatesUsernameDisplayNameAndPasswordBeforeCreatingAdmin() {
        assertThrows(IllegalArgumentException.class, () -> authentication.createFirstAdmin("a", "Nombre", "clave-muy-segura".toCharArray()));
        assertThrows(IllegalArgumentException.class, () -> authentication.createFirstAdmin("admin", " ", "clave-muy-segura".toCharArray()));
        assertThrows(IllegalArgumentException.class, () -> authentication.createFirstAdmin("admin", "Nombre", "short".toCharArray()));
        assertFalse(authentication.hasAnyUsers());
    }
}
