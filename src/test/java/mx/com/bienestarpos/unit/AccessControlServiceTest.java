package mx.com.bienestarpos.unit;

import mx.com.bienestarpos.model.Permission;
import mx.com.bienestarpos.model.User;
import mx.com.bienestarpos.service.AccessControlService;
import mx.com.bienestarpos.util.CurrentSession;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@Tag("unit")
class AccessControlServiceTest {
    @AfterEach void clearSession() { CurrentSession.clear(); }

    @Test void administratorCanAccessEveryPermission() {
        CurrentSession.start(new User(1, "admin", "Admin", "ADMIN"));
        for (Permission permission : Permission.values()) assertTrue(AccessControlService.allows(permission), permission.name());
    }

    @Test void cashierHasPointOfSaleCatalogReadOwnSalesAndOperationalCashPermissions() {
        CurrentSession.start(new User(2, "cashier", "Cashier", "CAJERO"));
        assertTrue(AccessControlService.allows(Permission.POS));
        assertTrue(AccessControlService.allows(Permission.PRODUCT_READ));
        assertTrue(AccessControlService.allows(Permission.SALES_READ));
        assertTrue(AccessControlService.allows(Permission.RETURNS));
        assertTrue(AccessControlService.allows(Permission.CASH_OPEN));
        assertTrue(AccessControlService.allows(Permission.CASH_MOVEMENT));
        assertTrue(AccessControlService.allows(Permission.CASH_X_READ));
        assertTrue(AccessControlService.allows(Permission.CASH_Z_CLOSE));
        assertTrue(AccessControlService.allows(Permission.CASH_HISTORY_OWN));
        for (Permission permission : Permission.values()) {
            if (!java.util.Set.of(Permission.POS, Permission.PRODUCT_READ, Permission.SALES_READ,
                    Permission.RETURNS, Permission.CASH_OPEN, Permission.CASH_MOVEMENT, Permission.CASH_X_READ,
                    Permission.CASH_Z_CLOSE, Permission.CASH_HISTORY_OWN).contains(permission))
                assertFalse(AccessControlService.allows(permission), permission.name());
        }
    }

    @Test void managerHasReturnsAllCashHistoryAndPosOverrideAuthority() {
        CurrentSession.start(new User(3, "encargado", "Encargado", "ENCARGADO"));
        assertTrue(AccessControlService.canAuthorizePosOverrides());
        var allowed = java.util.Set.of(Permission.POS, Permission.PRODUCT_READ, Permission.SALES_READ,
                Permission.RETURNS, Permission.CASH_OPEN, Permission.CASH_MOVEMENT,
                Permission.CASH_X_READ, Permission.CASH_Z_CLOSE, Permission.CASH_HISTORY_OWN,
                Permission.CASH_HISTORY_ALL);
        for (Permission permission : Permission.values()) {
            assertEquals(allowed.contains(permission), AccessControlService.allows(permission), permission.name());
        }
    }

    @Test void missingSessionIsDenied() {
        assertFalse(AccessControlService.allows(Permission.POS));
        assertThrows(SecurityException.class, () -> AccessControlService.require(Permission.POS));
    }
}
