package mx.com.bienestarpos.integration;

import mx.com.bienestarpos.config.DatabaseInitializer;
import mx.com.bienestarpos.config.DatabaseConnection;
import mx.com.bienestarpos.dao.impl.SqliteUserAdministrationDao;
import mx.com.bienestarpos.dao.impl.SqliteSaleDao;
import mx.com.bienestarpos.dao.impl.SqliteUserDao;
import mx.com.bienestarpos.model.*;
import mx.com.bienestarpos.service.AuthenticationService;
import mx.com.bienestarpos.service.UserManagementService;
import mx.com.bienestarpos.service.SalesHistoryService;
import mx.com.bienestarpos.util.CurrentSession;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

@Tag("integration")
class UserAdministrationIntegrationTest {
    @TempDir Path tempDir;
    private UserManagementService management;
    private AuthenticationService authentication;
    private long adminId;

    @BeforeEach void setUp() {
        System.setProperty("bienestarpos.db.path", tempDir.resolve("accounts.db").toString());
        DatabaseInitializer.initialize();
        authentication = new AuthenticationService(new SqliteUserDao());
        User admin = authentication.createFirstAdmin("admin", "Admin Uno", "admin-password-01".toCharArray());
        adminId = admin.id();
        CurrentSession.start(admin);
        management = new UserManagementService(new SqliteUserAdministrationDao());
    }

    @AfterEach void tearDown() { CurrentSession.clear(); System.clearProperty("bienestarpos.db.path"); }

    @Test void createsPersistsFiltersAuditsDeactivatesAndReactivatesAccount() {
        ManagedUser cashier = management.create("Ana", "López", "ana.caja", UserRole.CAJERO,
                "caja-password-01".toCharArray(), "caja-password-01".toCharArray());
        assertEquals(1, management.search(new UserSearchFilter("ana", null, true)).size());
        assertEquals(1, management.search(new UserSearchFilter(null, UserRole.CAJERO, true)).size());
        assertTrue(management.search(new UserSearchFilter(null, null, false)).isEmpty());
        assertTrue(authentication.authenticate("ana.caja", "caja-password-01".toCharArray()).isPresent());

        management.setActive(cashier.id(), false);
        assertEquals(1, management.search(new UserSearchFilter(null, UserRole.CAJERO, false)).size());
        assertTrue(authentication.authenticate("ana.caja", "caja-password-01".toCharArray()).isEmpty());
        management.setActive(cashier.id(), true);
        assertTrue(authentication.authenticate("ana.caja", "caja-password-01".toCharArray()).isPresent());

        var audit = management.audit(cashier.id());
        assertEquals(3, audit.size());
        assertTrue(audit.stream().allMatch(event -> !event.details().contains("caja-password-01")));
    }

    @Test void validatesDuplicateUsernamePasswordConfirmationAndProtectsLastAdministrator() {
        ManagedUser cashier = management.create("Ana", "López", "ana.caja", UserRole.CAJERO,
                "caja-password-01".toCharArray(), "caja-password-01".toCharArray());
        assertThrows(IllegalArgumentException.class, () -> management.create("Otra", "Persona", "ana.caja", UserRole.CAJERO,
                "caja-password-02".toCharArray(), "caja-password-02".toCharArray()));
        assertThrows(IllegalArgumentException.class, () -> management.create("Otra", "Persona", "otra.caja", UserRole.CAJERO,
                "caja-password-02".toCharArray(), "different-password".toCharArray()));
        assertThrows(IllegalArgumentException.class, () -> management.update(adminId, "Admin", "Uno", "admin", UserRole.CAJERO));
        assertThrows(IllegalStateException.class, () -> new SqliteUserAdministrationDao()
                .updateUser(adminId, "Admin", "Uno", "admin", UserRole.CAJERO, adminId));
        assertThrows(IllegalArgumentException.class, () -> management.setActive(adminId, false));
        assertEquals(UserRole.CAJERO, management.search(new UserSearchFilter("ana", null, true)).getFirst().role());
        assertTrue(management.audit(cashier.id()).stream().anyMatch(event -> event.action().equals("CREATE")));
    }

    @Test void resetPasswordChangesAuthenticationWithoutDeletingAccount() {
        ManagedUser cashier = management.create("Ana", "López", "ana.caja", UserRole.CAJERO,
                "caja-password-01".toCharArray(), "caja-password-01".toCharArray());
        management.resetPassword(cashier.id(), "caja-password-02".toCharArray(), "caja-password-02".toCharArray());
        assertTrue(authentication.authenticate("ana.caja", "caja-password-01".toCharArray()).isEmpty());
        assertTrue(authentication.authenticate("ana.caja", "caja-password-02".toCharArray()).isPresent());
        assertEquals(2, management.search(new UserSearchFilter("", null, null)).size());
        assertTrue(management.audit(cashier.id()).stream().anyMatch(event -> event.action().equals("PASSWORD_RESET")));
    }

    @Test void existingSaleRetainsCashierIdentityAfterAccountRename() throws Exception {
        ManagedUser cashier = management.create("Ana", "López", "ana.caja", UserRole.CAJERO,
                "caja-password-01".toCharArray(), "caja-password-01".toCharArray());
        try (var connection = DatabaseConnection.getConnection(); var statement = connection.createStatement()) {
            statement.executeUpdate("INSERT INTO sale(folio,idempotency_key,sold_at,cashier_user_id,cashier_username_snapshot,cashier_name_snapshot,subtotal,discount_total,total,status) VALUES('T-TEST','K-TEST','2026-11-26T10:00:00'," + cashier.id() + ",'ana.caja','Ana López',10,0,10,'COMPLETED')");
            statement.executeUpdate("INSERT INTO sale_payment(sale_id,payment_method,amount_received,change_amount) VALUES(last_insert_rowid(),'CASH',10,0)");
        }

        management.update(cashier.id(), "Ana María", "López", "ana.nueva", UserRole.CAJERO);
        CurrentSession.start(new User(cashier.id(), "ana.nueva", "Ana María López", "CAJERO"));
        var result = new SalesHistoryService(new SqliteSaleDao()).search(new SaleSearchFilter("T-TEST", null, null, null));
        assertEquals(1, result.size());
        assertEquals("ana.caja", result.getFirst().cashierUsername());
        assertEquals("Ana López", result.getFirst().cashierName());
    }
}
